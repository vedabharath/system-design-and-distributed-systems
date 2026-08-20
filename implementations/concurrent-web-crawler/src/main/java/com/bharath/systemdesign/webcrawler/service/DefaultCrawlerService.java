package com.bharath.systemdesign.webcrawler.service;
import com.bharath.systemdesign.webcrawler.api.exception.*;
import com.bharath.systemdesign.webcrawler.config.CrawlerProperties;
import com.bharath.systemdesign.webcrawler.domain.*;
import com.bharath.systemdesign.webcrawler.normalize.UrlNormalizer;
import com.bharath.systemdesign.webcrawler.repository.*;
import org.slf4j.*;
import org.springframework.stereotype.Service;
import java.util.UUID;
@Service
public class DefaultCrawlerService implements CrawlerService {
    private static final Logger log=LoggerFactory.getLogger(DefaultCrawlerService.class);private final CrawlJobRepository jobs;private final CrawlResultRepository results;private final CrawlCoordinator coordinator;private final CrawlerProperties properties;private final UrlNormalizer normalizer;
    public DefaultCrawlerService(CrawlJobRepository jobs,CrawlResultRepository results,CrawlCoordinator coordinator,CrawlerProperties properties,UrlNormalizer normalizer){this.jobs=jobs;this.results=results;this.coordinator=coordinator;this.properties=properties;this.normalizer=normalizer;}
    public CrawlSubmissionResponse submit(CrawlRequest request){validate(request);UUID id=UUID.randomUUID();CrawlJob job=jobs.save(new CrawlJob(id,request));log.info("Created crawl job {}",id);coordinator.start(job);return new CrawlSubmissionResponse(id,job.status(),"/api/v1/crawl-jobs/"+id,"/api/v1/crawl-jobs/"+id+"/results");}
    public CrawlJobSnapshot status(UUID id){CrawlJob job=find(id);CrawlContext c=coordinator.findContext(id).orElse(null);return new CrawlJobSnapshot(id,job.status(),job.scheduled(),job.completed(),job.failed(),job.skipped(),job.retries(),c==null?0:c.readyQueue.size(),c==null?0:c.delayedOutstanding.get(),c==null?0:c.activeWorkers.get(),c==null?0:c.inFlight.get(),c==null?0:c.visitedUrls.size(),job.createdAt(),job.startedAt(),job.completedAt(),job.cancellationRequested(),job.partialReason(),job.fatalError());}
    public PaginatedResponse<CrawlResult> results(UUID id,int page,int size){find(id);return results.findByJobId(id,page,size);}
    public CrawlJobSnapshot cancel(UUID id){find(id);coordinator.cancel(id);return status(id);}
    private CrawlJob find(UUID id){return jobs.findById(id).orElseThrow(()->new JobNotFoundException(id));}
    private void validate(CrawlRequest q){CrawlerProperties.Limits l=properties.limits();
        if(q.workerCount()>l.maxWorkerCount())bad("workerCount exceeds global maximum of "+l.maxWorkerCount());if(q.maxDepth()>l.maxDepth())bad("maxDepth exceeds global maximum of "+l.maxDepth());if(q.maxPages()>l.maxPages())bad("maxPages exceeds global maximum of "+l.maxPages());if(q.queueCapacity()>l.maxQueueCapacity())bad("queueCapacity exceeds global maximum of "+l.maxQueueCapacity());if(q.requestTimeoutSeconds()>l.maxRequestTimeoutSeconds())bad("requestTimeoutSeconds exceeds global maximum of "+l.maxRequestTimeoutSeconds());if(q.maxResponseBytes()>l.maxResponseBytes())bad("maxResponseBytes exceeds global maximum of "+l.maxResponseBytes());if(q.retryInitialDelayMillis()>q.retryMaxDelayMillis())bad("retryInitialDelayMillis must not exceed retryMaxDelayMillis");for(String seed:q.seedUrls())try{normalizer.normalize(seed);}catch(IllegalArgumentException e){bad("Invalid seed URL: "+seed);}}
    private void bad(String message){throw new InvalidCrawlRequestException(message);}
}
