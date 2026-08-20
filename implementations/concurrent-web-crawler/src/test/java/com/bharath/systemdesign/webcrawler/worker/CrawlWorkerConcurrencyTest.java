package com.bharath.systemdesign.webcrawler.worker;
import com.bharath.systemdesign.webcrawler.TestRequests;
import com.bharath.systemdesign.webcrawler.config.CrawlerProperties;
import com.bharath.systemdesign.webcrawler.domain.*;
import com.bharath.systemdesign.webcrawler.lifecycle.DefaultCrawlCompletionTracker;
import com.bharath.systemdesign.webcrawler.ratelimit.PerDomainRateLimiter;
import org.junit.jupiter.api.Test;
import java.net.URI;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.*;
class CrawlWorkerConcurrencyTest {
    @Test void fixedWorkersProcessConcurrentlyWithoutExceedingWorkerCount()throws Exception{
        CrawlRequest q=TestRequests.request("http://localhost",0,4,3);CrawlContext c=new CrawlContext(new CrawlJob(UUID.randomUUID(),q),new PerDomainRateLimiter(1000,3));c.job.start();
        for(int i=0;i<4;i++){c.readyQueue.add(new CrawlTask(c.job.jobId(),URI.create("http://localhost/"+i),null,0,1,Instant.now()));c.outstandingTasks.incrementAndGet();}
        CountDownLatch entered=new CountDownLatch(3),release=new CountDownLatch(1);AtomicInteger active=new AtomicInteger(),maximum=new AtomicInteger();
        var processor=(com.bharath.systemdesign.webcrawler.service.CrawlProcessor)(context,task)->{int now=active.incrementAndGet();maximum.accumulateAndGet(now,Math::max);entered.countDown();try{release.await(2,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}finally{active.decrementAndGet();context.outstandingTasks.decrementAndGet();context.job.completedOne();}};
        var tracker=new DefaultCrawlCompletionTracker();var props=new CrawlerProperties(new CrawlerProperties.Limits(10,10,10,10,10,1000),new CrawlerProperties.Defaults("test",1,10));
        for(int i=0;i<3;i++)c.workerExecutor.submit(new CrawlWorker(c,processor,tracker,props));assertThat(entered.await(2,TimeUnit.SECONDS)).isTrue();assertThat(maximum.get()).isEqualTo(3);release.countDown();c.workerExecutor.shutdown();assertThat(c.workerExecutor.awaitTermination(3,TimeUnit.SECONDS)).isTrue();assertThat(maximum.get()).isLessThanOrEqualTo(q.workerCount());c.retryDispatcher.shutdownNow();
    }
}
