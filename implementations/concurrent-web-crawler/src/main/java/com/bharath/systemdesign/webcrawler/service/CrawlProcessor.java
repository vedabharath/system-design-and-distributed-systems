package com.bharath.systemdesign.webcrawler.service;
import com.bharath.systemdesign.webcrawler.domain.*;
public interface CrawlProcessor { void process(CrawlContext context, CrawlTask task); }
