package com.bharath.systemdesign.webcrawler.retry;
import com.bharath.systemdesign.webcrawler.domain.*;
import org.springframework.stereotype.Component;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.OptionalLong;
import java.util.concurrent.ThreadLocalRandom;
@Component
public class ExponentialBackoffRetryPolicy implements RetryPolicy {
    public boolean shouldRetry(CrawlTask task,FetchResult r,CrawlRequest q){if(task.attempt()>q.maxRetries())return false;return r.errorCode()==CrawlErrorCode.IO_ERROR||r.errorCode()==CrawlErrorCode.HTTP_TIMEOUT||r.statusCode()==429||r.statusCode()==500||r.statusCode()==502||r.statusCode()==503||r.statusCode()==504;}
    public long delayMillis(CrawlTask task,FetchResult r,CrawlRequest q){OptionalLong header=retryAfterMillis(r);if(header.isPresent())return Math.min(q.retryMaxDelayMillis(),header.getAsLong());long factor=1L<<Math.min(30,task.attempt()-1);long base=Math.min(q.retryMaxDelayMillis(),saturatedMultiply(q.retryInitialDelayMillis(),factor));if(!q.retryJitterEnabled()||base==0)return base;return ThreadLocalRandom.current().nextLong(base+1);}
    public OptionalLong retryAfterMillis(FetchResult r){String value=r.headers().entrySet().stream().filter(e->e.getKey().equalsIgnoreCase("Retry-After")).flatMap(e->e.getValue().stream()).findFirst().orElse(null);if(value==null)return OptionalLong.empty();try{return OptionalLong.of(Math.max(0,Long.parseLong(value.trim())*1000));}catch(NumberFormatException ignored){try{return OptionalLong.of(Math.max(0,Duration.between(Instant.now(),ZonedDateTime.parse(value,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()).toMillis()));}catch(RuntimeException bad){return OptionalLong.empty();}}}
    private long saturatedMultiply(long a,long b){try{return Math.multiplyExact(a,b);}catch(ArithmeticException e){return Long.MAX_VALUE;}}
}
