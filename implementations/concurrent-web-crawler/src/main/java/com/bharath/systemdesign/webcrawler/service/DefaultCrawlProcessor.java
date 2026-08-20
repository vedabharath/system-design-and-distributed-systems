package com.bharath.systemdesign.webcrawler.service;

import com.bharath.systemdesign.webcrawler.config.CrawlerProperties;
import com.bharath.systemdesign.webcrawler.domain.*;
import com.bharath.systemdesign.webcrawler.fetch.PageFetcher;
import com.bharath.systemdesign.webcrawler.filter.UrlFilter;
import com.bharath.systemdesign.webcrawler.metrics.CrawlMetricsCollector;
import com.bharath.systemdesign.webcrawler.normalize.UrlNormalizer;
import com.bharath.systemdesign.webcrawler.parser.*;
import com.bharath.systemdesign.webcrawler.ratelimit.DomainRateLimiter;
import com.bharath.systemdesign.webcrawler.repository.CrawlResultRepository;
import com.bharath.systemdesign.webcrawler.retry.RetryPolicy;
import com.bharath.systemdesign.webcrawler.scheduler.CrawlTaskScheduler;
import org.slf4j.*;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.time.Instant;
import java.util.*;

@Component
public class DefaultCrawlProcessor implements CrawlProcessor {
    private static final Logger log=LoggerFactory.getLogger(DefaultCrawlProcessor.class);
    private final PageFetcher fetcher;private final ParserRegistry parsers;private final RetryPolicy retries;private final CrawlTaskScheduler scheduler;private final CrawlResultRepository results;private final CrawlMetricsCollector metrics;private final CrawlerProperties properties;private final UrlNormalizer normalizer;private final UrlFilter urlFilter;
    public DefaultCrawlProcessor(PageFetcher fetcher,ParserRegistry parsers,RetryPolicy retries,CrawlTaskScheduler scheduler,CrawlResultRepository results,CrawlMetricsCollector metrics,CrawlerProperties properties,UrlNormalizer normalizer,UrlFilter urlFilter){this.fetcher=fetcher;this.parsers=parsers;this.retries=retries;this.scheduler=scheduler;this.results=results;this.metrics=metrics;this.properties=properties;this.normalizer=normalizer;this.urlFilter=urlFilter;}
    public void process(CrawlContext c,CrawlTask task){boolean terminal=true;DomainRateLimiter.Permit permit=null;
        try{
            if(c.job.cancellationRequested())return;
            permit=c.rateLimiter.tryAcquire(task.uri());if(!permit.acquired()){terminal=!scheduler.scheduleDelayed(c,task,permit.retryAfterMillis(),false);return;}
            c.activeWorkers.incrementAndGet();log.debug("Fetching URL for job {} attempt {}",c.job.jobId(),task.attempt());
            CrawlRequest q=c.job.request();FetchResult fetched=fetcher.fetch(task.uri(),new FetchOptions(q.followRedirects(),q.requestTimeoutSeconds(),q.maxResponseBytes(),properties.defaults().userAgent()));metrics.fetched(c.job.jobId());
            if(c.job.cancellationRequested())return;
            if(retries.shouldRetry(task,fetched,q)){CrawlTask next=new CrawlTask(task.jobId(),task.uri(),task.parentUri(),task.depth(),task.attempt()+1,task.discoveredAt());terminal=!scheduler.scheduleDelayed(c,next,retries.delayMillis(task,fetched,q),true);return;}
            ParsedPage page=null;CrawlErrorCode code=fetched.errorCode();String message=fetched.errorMessage();
            URI requestedNormalized=normalizer.normalize(task.uri()), finalNormalized=normalizer.normalize(fetched.finalUri());boolean redirected=!requestedNormalized.equals(finalNormalized),redirectDuplicate=false;
            if(redirected){UrlFilter.Decision redirectDecision=urlFilter.evaluate(finalNormalized,task.depth(),q);if(!redirectDecision.allowed()){code=redirectDecision.errorCode();message="Redirect target rejected: "+redirectDecision.message();}else redirectDuplicate=!c.visitedUrls.add(finalNormalized.toString());}
            if(fetched.successful()&&code==null&&!redirectDuplicate){
                Optional<ContentParser> parser=parsers.find(fetched.contentType());
                if(parser.isEmpty()){code=CrawlErrorCode.UNSUPPORTED_CONTENT_TYPE;message="No parser for content type: "+fetched.contentType();c.job.markPartial(PartialCompletionReason.UNSUPPORTED_CONTENT);}
                else try{page=parser.get().parse(fetched.body(),fetched.finalUri(),q.extractImages());}catch(RuntimeException e){code=CrawlErrorCode.PARSING_ERROR;message="Content parsing failed";}
            }
            if(code==CrawlErrorCode.RESPONSE_TOO_LARGE)c.job.markPartial(PartialCompletionReason.RESPONSE_SIZE_EXCEEDED);
            if(code!=null){c.job.failedOne();metrics.failed(c.job.jobId());}else c.job.completedOne();
            List<String> links=page==null?List.of():page.links().stream().map(URI::toString).toList();List<String> images=page==null?List.of():page.imageUrls().stream().map(URI::toString).toList();
            results.save(c.job.jobId(),new CrawlResult(task.uri().toString(),fetched.finalUri().toString(),task.parentUri()==null?null:task.parentUri().toString(),task.depth(),fetched.statusCode(),fetched.contentType(),page==null?null:page.title(),links,images,task.attempt(),fetched.latencyMillis(),Instant.now(),code,message));
            if(page!=null&&!c.job.cancellationRequested())for(URI link:page.links())scheduler.schedule(c,link,fetched.finalUri(),task.depth()+1);
            log.debug("Fetch completed for job {}",c.job.jobId());
        }catch(RuntimeException e){c.job.failedOne();metrics.failed(c.job.jobId());results.save(c.job.jobId(),new CrawlResult(task.uri().toString(),task.uri().toString(),task.parentUri()==null?null:task.parentUri().toString(),task.depth(),0,"",null,List.of(),List.of(),task.attempt(),0,Instant.now(),CrawlErrorCode.INTERNAL_ERROR,"Task processing failed"));log.error("Task failed for job {}",c.job.jobId(),e);}
        finally{if(permit!=null&&permit.acquired()){c.rateLimiter.release(permit);c.activeWorkers.decrementAndGet();}if(terminal)c.outstandingTasks.updateAndGet(v->Math.max(0,v-1));}
    }
}
