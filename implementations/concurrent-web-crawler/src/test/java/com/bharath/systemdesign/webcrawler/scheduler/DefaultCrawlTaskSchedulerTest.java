package com.bharath.systemdesign.webcrawler.scheduler;
import com.bharath.systemdesign.webcrawler.TestRequests;
import com.bharath.systemdesign.webcrawler.config.CrawlerProperties;
import com.bharath.systemdesign.webcrawler.domain.*;
import com.bharath.systemdesign.webcrawler.filter.*;
import com.bharath.systemdesign.webcrawler.metrics.InMemoryCrawlMetricsCollector;
import com.bharath.systemdesign.webcrawler.normalize.*;
import com.bharath.systemdesign.webcrawler.ratelimit.PerDomainRateLimiter;
import org.junit.jupiter.api.*;
import java.net.URI;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
class DefaultCrawlTaskSchedulerTest {
    private DefaultCrawlTaskScheduler scheduler;
    @BeforeEach void setup(){UrlNormalizer n=new DefaultUrlNormalizer(new PreservingQueryParameterCanonicalizer());UrlFilter filter=(uri,depth,q)->depth<=q.maxDepth()?UrlFilter.Decision.allow():UrlFilter.Decision.reject(CrawlErrorCode.INVALID_URL,"depth");scheduler=new DefaultCrawlTaskScheduler(n,filter,new InMemoryCrawlMetricsCollector(),new CrawlerProperties(new CrawlerProperties.Limits(64,20,1000,1000,30,1000000),new CrawlerProperties.Defaults("test",1,10)));}
    @Test void concurrentDeduplicationIsAtomic()throws Exception{CrawlContext c=context(100,100);ExecutorService pool=Executors.newFixedThreadPool(16);CyclicBarrier barrier=new CyclicBarrier(16);List<Future<Boolean>> futures=new ArrayList<>();for(int i=0;i<16;i++)futures.add(pool.submit(()->{barrier.await();return scheduler.schedule(c,URI.create("HTTP://LOCALHOST:80/a#x"),null,0);}));long accepted=0;for(Future<Boolean> f:futures)if(f.get())accepted++;pool.shutdownNow();assertThat(accepted).isOne();assertThat(c.readyQueue).hasSize(1);assertThat(c.visitedUrls).containsExactly("http://localhost/a");close(c);}
    @Test void pageLimitNeverOvershootsUnderConcurrentScheduling()throws Exception{CrawlContext c=context(5,20);ExecutorService pool=Executors.newFixedThreadPool(20);List<Future<Boolean>> fs=new ArrayList<>();for(int i=0;i<20;i++){int x=i;fs.add(pool.submit(()->scheduler.schedule(c,URI.create("http://localhost/"+x),null,0)));}for(Future<Boolean> f:fs)f.get();pool.shutdownNow();assertThat(c.pageReservations.get()).isEqualTo(5);assertThat(c.job.scheduled()).isEqualTo(5);assertThat(c.job.partialReason()).isEqualTo(PartialCompletionReason.MAX_PAGES_REACHED);close(c);}
    @Test void enforcesDepthWithoutReservingPage(){CrawlContext c=context(10,10);assertThat(scheduler.schedule(c,URI.create("http://localhost/deep"),null,2)).isFalse();assertThat(c.pageReservations.get()).isZero();close(c);}
    @Test void queueSaturationRollsBackReservationAndVisitedState(){CrawlContext c=context(10,1);assertThat(scheduler.schedule(c,URI.create("http://localhost/1"),null,0)).isTrue();assertThat(scheduler.schedule(c,URI.create("http://localhost/2"),null,0)).isFalse();assertThat(c.pageReservations.get()).isOne();assertThat(c.visitedUrls).doesNotContain("http://localhost/2");assertThat(c.job.partialReason()).isEqualTo(PartialCompletionReason.QUEUE_CAPACITY_REACHED);close(c);}
    private CrawlContext context(int maxPages,int queue){CrawlRequest base=TestRequests.request("http://localhost",1,maxPages,1);CrawlRequest q=new CrawlRequest(base.seedUrls(),base.maxDepth(),base.maxPages(),base.workerCount(),base.allowedDomains(),true,true,2,3,queue,1000,1,1000,1,10,false);return new CrawlContext(new CrawlJob(UUID.randomUUID(),q),new PerDomainRateLimiter(1000,1));}
    private void close(CrawlContext c){c.workerExecutor.shutdownNow();c.retryDispatcher.shutdownNow();}
}
