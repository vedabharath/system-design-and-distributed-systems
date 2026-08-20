package com.bharath.systemdesign.webcrawler.service;
import com.bharath.systemdesign.webcrawler.domain.*;
import java.util.*;
public interface CrawlCoordinator { CrawlContext start(CrawlJob job); Optional<CrawlContext> findContext(UUID jobId); boolean cancel(UUID jobId); void shutdownAll(); }
