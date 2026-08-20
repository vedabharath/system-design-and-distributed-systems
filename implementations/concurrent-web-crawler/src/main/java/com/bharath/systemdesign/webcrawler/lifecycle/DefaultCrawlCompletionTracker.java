package com.bharath.systemdesign.webcrawler.lifecycle;
import com.bharath.systemdesign.webcrawler.domain.*;
import org.slf4j.*;
import org.springframework.stereotype.Component;
@Component
public class DefaultCrawlCompletionTracker implements CrawlCompletionTracker {
    private static final Logger log=LoggerFactory.getLogger(DefaultCrawlCompletionTracker.class);
    public void checkForCompletion(CrawlContext c){
        if(c.job.cancellationRequested()||c.job.status()!=CrawlStatus.RUNNING)return;
        if(c.outstandingTasks.get()!=0||!c.readyQueue.isEmpty()||!c.delayQueue.isEmpty()||c.delayedOutstanding.get()!=0||c.inFlight.get()!=0||c.scheduling.get()!=0)return;
        if(!c.completionTriggered.compareAndSet(false,true))return;
        if(c.job.cancellationRequested()){return;}
        CrawlStatus finalStatus=c.job.failed()>0||c.job.partialReason()!=null?CrawlStatus.PARTIALLY_COMPLETED:CrawlStatus.COMPLETED;
        c.job.complete(finalStatus);c.lifecycleOpen.set(false);c.retryDispatcher.shutdownNow();c.workerExecutor.shutdown();log.info("Job {} completed with status {}",c.job.jobId(),c.job.status());
    }
}
