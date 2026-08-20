package com.bharath.systemdesign.webcrawler.filter;
import com.bharath.systemdesign.webcrawler.domain.CrawlRequest;
import java.net.URI;
interface UrlRule { UrlFilter.Decision evaluate(URI uri, int depth, CrawlRequest request); }
