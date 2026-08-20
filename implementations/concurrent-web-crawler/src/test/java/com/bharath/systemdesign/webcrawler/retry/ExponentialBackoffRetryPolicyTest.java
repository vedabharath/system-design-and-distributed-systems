package com.bharath.systemdesign.webcrawler.retry;
import com.bharath.systemdesign.webcrawler.TestRequests;
import com.bharath.systemdesign.webcrawler.domain.*;
import org.junit.jupiter.api.Test;
import java.net.URI;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
class ExponentialBackoffRetryPolicyTest {
    private final ExponentialBackoffRetryPolicy policy=new ExponentialBackoffRetryPolicy();
    @Test void retriesTransientButNotPermanentErrorsWithinBudget(){var q=TestRequests.request("http://localhost",1,5,1);assertThat(policy.shouldRetry(task(1),result(503,CrawlErrorCode.HTTP_SERVER_ERROR),q)).isTrue();assertThat(policy.shouldRetry(task(1),result(404,CrawlErrorCode.HTTP_CLIENT_ERROR),q)).isFalse();assertThat(policy.shouldRetry(task(4),result(503,CrawlErrorCode.HTTP_SERVER_ERROR),q)).isFalse();}
    @Test void honorsRetryAfterAndExponentialCap(){var q=TestRequests.request("http://localhost",1,5,1);var r=new FetchResult(URI.create("http://localhost"),429,Map.of("retry-after",List.of("2")),"",new byte[0],1,CrawlErrorCode.HTTP_CLIENT_ERROR,"429");assertThat(policy.delayMillis(task(1),r,q)).isEqualTo(100);assertThat(policy.delayMillis(task(3),result(503,CrawlErrorCode.HTTP_SERVER_ERROR),q)).isEqualTo(40);}
    private CrawlTask task(int attempt){return new CrawlTask(UUID.randomUUID(),URI.create("http://localhost/"),null,0,attempt,Instant.now());}
    private FetchResult result(int status,CrawlErrorCode code){return new FetchResult(URI.create("http://localhost/"),status,Map.of(),"",new byte[0],1,code,"x");}
}
