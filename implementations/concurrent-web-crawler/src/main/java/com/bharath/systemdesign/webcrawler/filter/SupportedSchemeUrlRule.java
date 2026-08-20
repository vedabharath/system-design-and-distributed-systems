package com.bharath.systemdesign.webcrawler.filter;
import com.bharath.systemdesign.webcrawler.domain.*;
import org.springframework.stereotype.Component;
import java.net.URI;
@Component
class SupportedSchemeUrlRule implements UrlRule {
    public UrlFilter.Decision evaluate(URI uri,int depth,CrawlRequest request) { return "http".equals(uri.getScheme())||"https".equals(uri.getScheme()) ? UrlFilter.Decision.allow() : UrlFilter.Decision.reject(CrawlErrorCode.UNSUPPORTED_SCHEME,"Only HTTP and HTTPS are supported"); }
}
