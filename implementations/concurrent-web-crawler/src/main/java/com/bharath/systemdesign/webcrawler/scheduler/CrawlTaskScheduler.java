package com.bharath.systemdesign.webcrawler.scheduler;
import com.bharath.systemdesign.webcrawler.domain.*;
import java.net.URI;
public interface CrawlTaskScheduler {
    boolean schedule(CrawlContext context, URI uri, URI parentUri, int depth);
    boolean scheduleDelayed(CrawlContext context, CrawlTask task, long delayMillis, boolean retry);
}
