package com.bharath.systemdesign.webcrawler.worker;
import com.bharath.systemdesign.webcrawler.domain.*;
import com.bharath.systemdesign.webcrawler.lifecycle.CrawlCompletionTracker;
import java.util.concurrent.TimeUnit;
public final class RetryDispatcher implements Runnable {
    private final CrawlContext context;private final CrawlCompletionTracker tracker;
    public RetryDispatcher(CrawlContext context,CrawlCompletionTracker tracker){this.context=context;this.tracker=tracker;}
    public void run(){try{while(context.lifecycleOpen.get()&&!context.job.cancellationRequested()){DelayedCrawlTask delayed=context.delayQueue.poll(100,TimeUnit.MILLISECONDS);if(delayed==null){tracker.checkForCompletion(context);continue;}try{while(context.lifecycleOpen.get()&&!context.job.cancellationRequested()&&!context.readyQueue.offer(delayed.task(),50,TimeUnit.MILLISECONDS)){} }finally{context.delayedOutstanding.updateAndGet(v->Math.max(0,v-1));}tracker.checkForCompletion(context);}}catch(InterruptedException e){Thread.currentThread().interrupt();}finally{tracker.checkForCompletion(context);}}
}
