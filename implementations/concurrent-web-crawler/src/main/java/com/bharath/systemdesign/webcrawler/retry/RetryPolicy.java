package com.bharath.systemdesign.webcrawler.retry;
import com.bharath.systemdesign.webcrawler.domain.*;
import java.util.OptionalLong;
public interface RetryPolicy { boolean shouldRetry(CrawlTask task, FetchResult result, CrawlRequest request); long delayMillis(CrawlTask task, FetchResult result, CrawlRequest request); OptionalLong retryAfterMillis(FetchResult result); }
