package com.bharath.systemdesign.webcrawler.filter;
import com.bharath.systemdesign.webcrawler.domain.*;
import org.springframework.stereotype.Component;
import java.net.URI;
@Component
class MaximumDepthUrlRule implements UrlRule {
    public UrlFilter.Decision evaluate(URI uri,int depth,CrawlRequest request) { return depth<=request.maxDepth()?UrlFilter.Decision.allow():UrlFilter.Decision.reject(CrawlErrorCode.INVALID_URL,"Maximum depth exceeded"); }
}
