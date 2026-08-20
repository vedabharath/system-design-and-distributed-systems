package com.bharath.systemdesign.webcrawler.lifecycle;
import com.bharath.systemdesign.webcrawler.domain.CrawlContext;
public interface CrawlCompletionTracker { void checkForCompletion(CrawlContext context); }
