package com.bharath.systemdesign.webcrawler.ratelimit;
import java.net.URI;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
public class PerDomainRateLimiter implements DomainRateLimiter {
    private final double requestsPerSecond; private final int maxConcurrent; private final ConcurrentMap<String,State> states=new ConcurrentHashMap<>();
    public PerDomainRateLimiter(double rps,int maxConcurrent){this.requestsPerSecond=rps;this.maxConcurrent=maxConcurrent;}
    public Permit tryAcquire(URI uri){String domain=uri.getHost().toLowerCase();State s=states.computeIfAbsent(domain,k->new State(maxConcurrent));if(!s.concurrent.tryAcquire())return new Permit(false,10,domain);long now=System.nanoTime(), interval=(long)(1_000_000_000d/requestsPerSecond);while(true){long previous=s.nextNanos.get();long allowed=Math.max(now,previous);if(allowed>now){s.concurrent.release();return new Permit(false,Math.max(1,TimeUnit.NANOSECONDS.toMillis(allowed-now)),domain);}if(s.nextNanos.compareAndSet(previous,allowed+interval))return new Permit(true,0,domain);}}
    public void release(Permit permit){if(permit!=null&&permit.acquired()){State s=states.get(permit.domain());if(s!=null)s.concurrent.release();}}
    private static final class State { final Semaphore concurrent; final AtomicLong nextNanos=new AtomicLong(); State(int max){concurrent=new Semaphore(max,true);} }
}
