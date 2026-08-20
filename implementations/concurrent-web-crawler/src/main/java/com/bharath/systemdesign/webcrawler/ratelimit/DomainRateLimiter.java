package com.bharath.systemdesign.webcrawler.ratelimit;
import java.net.URI;
public interface DomainRateLimiter {
    Permit tryAcquire(URI uri);
    void release(Permit permit);
    record Permit(boolean acquired, long retryAfterMillis, String domain) {}
}
