package com.bharath.systemdesign.webcrawler.scheduler;

import com.bharath.systemdesign.webcrawler.config.CrawlerProperties;
import com.bharath.systemdesign.webcrawler.domain.*;
import com.bharath.systemdesign.webcrawler.filter.UrlFilter;
import com.bharath.systemdesign.webcrawler.metrics.CrawlMetricsCollector;
import com.bharath.systemdesign.webcrawler.normalize.UrlNormalizer;
import org.slf4j.*;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Component
public class DefaultCrawlTaskScheduler implements CrawlTaskScheduler {
    private static final Logger log=LoggerFactory.getLogger(DefaultCrawlTaskScheduler.class);
    private final UrlNormalizer normalizer; private final UrlFilter filter; private final CrawlMetricsCollector metrics; private final CrawlerProperties properties;
    public DefaultCrawlTaskScheduler(UrlNormalizer normalizer,UrlFilter filter,CrawlMetricsCollector metrics,CrawlerProperties properties){this.normalizer=normalizer;this.filter=filter;this.metrics=metrics;this.properties=properties;}
    public boolean schedule(CrawlContext c,URI candidate,URI parent,int depth){
        if(c.job.cancellationRequested()||!c.acceptingNewUrls.get())return false;c.scheduling.incrementAndGet();
        String key=null; boolean visited=false,reserved=false,outstanding=false;
        try{
            if(c.job.cancellationRequested()||!c.acceptingNewUrls.get())return false;
            URI uri;try{uri=normalizer.normalize(candidate);}catch(IllegalArgumentException e){c.job.skippedOne();log.debug("Rejected invalid URL for job {}",c.job.jobId());return false;}
            UrlFilter.Decision decision=filter.evaluate(uri,depth,c.job.request());if(!decision.allowed()){c.job.skippedOne();return false;}
            key=uri.toString(); if(!c.visitedUrls.add(key)){log.debug("Deduplicated URL for job {}",c.job.jobId());return false;} visited=true;
            while(true){int current=c.pageReservations.get();if(current>=c.job.request().maxPages()){c.job.markPartial(PartialCompletionReason.MAX_PAGES_REACHED);c.acceptingNewUrls.set(false);c.visitedUrls.remove(key);log.info("Job {} reached maxPages",c.job.jobId());return false;}if(c.pageReservations.compareAndSet(current,current+1)){reserved=true;break;}}
            CrawlTask task=new CrawlTask(c.job.jobId(),uri,parent,depth,1,Instant.now());c.outstandingTasks.incrementAndGet();outstanding=true;
            boolean offered=c.readyQueue.offer(task,properties.defaults().queueOfferTimeoutMillis(),TimeUnit.MILLISECONDS);
            if(!offered){c.job.markPartial(PartialCompletionReason.QUEUE_CAPACITY_REACHED);c.job.skippedOne();c.acceptingNewUrls.set(false);log.warn("Ready queue saturated for job {}",c.job.jobId());return false;}
            c.job.scheduledOne();metrics.scheduled(c.job.jobId());log.debug("Scheduled URL for job {}",c.job.jobId());visited=reserved=outstanding=false;return true;
        }catch(InterruptedException e){Thread.currentThread().interrupt();return false;}
        finally{if(outstanding)c.outstandingTasks.decrementAndGet();if(reserved)c.pageReservations.decrementAndGet();if(visited&&key!=null)c.visitedUrls.remove(key);c.scheduling.decrementAndGet();}
    }
    public boolean scheduleDelayed(CrawlContext c,CrawlTask task,long delayMillis,boolean retry){if(c.job.cancellationRequested()||!c.lifecycleOpen.get())return false;c.delayedOutstanding.incrementAndGet();boolean added=c.delayQueue.offer(DelayedCrawlTask.after(task,delayMillis));if(!added){c.delayedOutstanding.decrementAndGet();return false;}if(retry){c.job.retriedOne();metrics.retried(c.job.jobId());log.debug("Scheduled retry for job {} attempt {}",c.job.jobId(),task.attempt());}else log.debug("Rate-delayed task for job {}",c.job.jobId());return true;}
}
