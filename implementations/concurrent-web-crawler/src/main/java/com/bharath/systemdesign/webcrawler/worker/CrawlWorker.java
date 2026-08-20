package com.bharath.systemdesign.webcrawler.worker;
import com.bharath.systemdesign.webcrawler.config.CrawlerProperties;
import com.bharath.systemdesign.webcrawler.domain.*;
import com.bharath.systemdesign.webcrawler.lifecycle.CrawlCompletionTracker;
import com.bharath.systemdesign.webcrawler.service.CrawlProcessor;
import org.slf4j.*;
import java.util.concurrent.TimeUnit;
public final class CrawlWorker implements Runnable {
    private static final Logger log=LoggerFactory.getLogger(CrawlWorker.class);private final CrawlContext context;private final CrawlProcessor processor;private final CrawlCompletionTracker tracker;private final long pollMillis;
    public CrawlWorker(CrawlContext context,CrawlProcessor processor,CrawlCompletionTracker tracker,CrawlerProperties properties){this.context=context;this.processor=processor;this.tracker=tracker;this.pollMillis=properties.defaults().workerPollMillis();}
    public void run(){try{while(context.lifecycleOpen.get()&&!context.job.cancellationRequested()){CrawlTask task=context.readyQueue.poll(pollMillis,TimeUnit.MILLISECONDS);if(task==null){tracker.checkForCompletion(context);continue;}context.inFlight.incrementAndGet();try{processor.process(context,task);}catch(Throwable e){log.error("Worker contained task failure for job {}",context.job.jobId(),e);}finally{context.inFlight.decrementAndGet();tracker.checkForCompletion(context);}}}catch(InterruptedException e){Thread.currentThread().interrupt();}finally{tracker.checkForCompletion(context);}}
}
