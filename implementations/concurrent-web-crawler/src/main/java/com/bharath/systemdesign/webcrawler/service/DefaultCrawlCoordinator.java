package com.bharath.systemdesign.webcrawler.service;
import com.bharath.systemdesign.webcrawler.config.CrawlerProperties;
import com.bharath.systemdesign.webcrawler.domain.*;
import com.bharath.systemdesign.webcrawler.lifecycle.CrawlCompletionTracker;
import com.bharath.systemdesign.webcrawler.ratelimit.PerDomainRateLimiter;
import com.bharath.systemdesign.webcrawler.scheduler.CrawlTaskScheduler;
import com.bharath.systemdesign.webcrawler.worker.*;
import org.slf4j.*;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
@Component
public class DefaultCrawlCoordinator implements CrawlCoordinator {
    private static final Logger log=LoggerFactory.getLogger(DefaultCrawlCoordinator.class);private final CrawlTaskScheduler scheduler;private final CrawlProcessor processor;private final CrawlCompletionTracker tracker;private final CrawlerProperties properties;private final Map<UUID,CrawlContext> contexts=new ConcurrentHashMap<>();
    public DefaultCrawlCoordinator(CrawlTaskScheduler scheduler,CrawlProcessor processor,CrawlCompletionTracker tracker,CrawlerProperties properties){this.scheduler=scheduler;this.processor=processor;this.tracker=tracker;this.properties=properties;}
    public CrawlContext start(CrawlJob job){CrawlContext c=new CrawlContext(job,new PerDomainRateLimiter(job.request().requestsPerSecondPerDomain(),job.request().maxConcurrentRequestsPerDomain()));contexts.put(job.jobId(),c);job.start();log.info("Starting crawl job {}",job.jobId());
        try{for(String seed:job.request().seedUrls())scheduler.schedule(c,URI.create(seed),null,0);c.retryDispatcher.submit(new RetryDispatcher(c,tracker));for(int i=0;i<job.request().workerCount();i++)c.workerExecutor.submit(new CrawlWorker(c,processor,tracker,properties));tracker.checkForCompletion(c);return c;}catch(RuntimeException e){job.failFatal("Unable to start crawl job");c.lifecycleOpen.set(false);c.workerExecutor.shutdownNow();c.retryDispatcher.shutdownNow();throw e;}}
    public Optional<CrawlContext> findContext(UUID id){return Optional.ofNullable(contexts.get(id));}
    public boolean cancel(UUID id){CrawlContext c=contexts.get(id);if(c==null)return false;if(isTerminal(c.job.status()))return c.job.status()==CrawlStatus.CANCELLED;c.job.cancel();c.acceptingNewUrls.set(false);c.lifecycleOpen.set(false);c.readyQueue.clear();c.delayQueue.clear();c.outstandingTasks.set(0);c.delayedOutstanding.set(0);c.workerExecutor.shutdownNow();c.retryDispatcher.shutdownNow();log.info("Cancelled crawl job {}",id);return true;}
    public void shutdownAll(){contexts.values().stream().filter(c->!isTerminal(c.job.status())).forEach(c->cancel(c.job.jobId()));}
    private boolean isTerminal(CrawlStatus s){return s==CrawlStatus.COMPLETED||s==CrawlStatus.PARTIALLY_COMPLETED||s==CrawlStatus.FAILED||s==CrawlStatus.CANCELLED;}
}
