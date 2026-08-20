package com.bharath.systemdesign.webcrawler.domain;
import java.util.concurrent.Delayed;
import java.util.concurrent.TimeUnit;
public record DelayedCrawlTask(CrawlTask task, long readyAtNanos) implements Delayed {
    public static DelayedCrawlTask after(CrawlTask task, long delayMillis) { return new DelayedCrawlTask(task, System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(Math.max(0, delayMillis))); }
    @Override public long getDelay(TimeUnit unit) { return unit.convert(readyAtNanos - System.nanoTime(), TimeUnit.NANOSECONDS); }
    @Override public int compareTo(Delayed other) { return Long.compare(getDelay(TimeUnit.NANOSECONDS), other.getDelay(TimeUnit.NANOSECONDS)); }
}
