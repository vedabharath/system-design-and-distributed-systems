package com.bharath.systemdesign.webcrawler.filter;
import com.bharath.systemdesign.webcrawler.domain.*;
import org.springframework.stereotype.Component;
import java.net.URI;
@Component
class RobotsUrlRule implements UrlRule {
    private final RobotsPolicy robotsPolicy; RobotsUrlRule(RobotsPolicy robotsPolicy){this.robotsPolicy=robotsPolicy;}
    public UrlFilter.Decision evaluate(URI uri,int depth,CrawlRequest request) { return robotsPolicy.isAllowed(uri)?UrlFilter.Decision.allow():UrlFilter.Decision.reject(CrawlErrorCode.ROBOTS_DISALLOWED,"robots policy disallows URL"); }
}
