package com.bharath.systemdesign.webcrawler.ratelimit;
import org.junit.jupiter.api.Test;
import java.net.URI;
import static org.assertj.core.api.Assertions.*;
class PerDomainRateLimiterTest {
    @Test void enforcesPerDomainConcurrencyAndReleasesPermit(){var limiter=new PerDomainRateLimiter(1000,1);var first=limiter.tryAcquire(URI.create("http://example.com/a"));assertThat(first.acquired()).isTrue();assertThat(limiter.tryAcquire(URI.create("http://example.com/b")).acquired()).isFalse();limiter.release(first);}
    @Test void rateLimitsSameDomainButSeparatesDomains(){var limiter=new PerDomainRateLimiter(1,2);var first=limiter.tryAcquire(URI.create("http://a.example/x"));assertThat(first.acquired()).isTrue();limiter.release(first);assertThat(limiter.tryAcquire(URI.create("http://a.example/y")).retryAfterMillis()).isPositive();assertThat(limiter.tryAcquire(URI.create("http://b.example/y")).acquired()).isTrue();}
}
