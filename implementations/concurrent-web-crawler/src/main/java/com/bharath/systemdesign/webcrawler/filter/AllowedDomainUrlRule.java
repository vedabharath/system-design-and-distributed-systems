package com.bharath.systemdesign.webcrawler.filter;
import com.bharath.systemdesign.webcrawler.domain.*;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.util.Locale;
@Component
class AllowedDomainUrlRule implements UrlRule {
    public UrlFilter.Decision evaluate(URI uri,int depth,CrawlRequest request) {
        String host=uri.getHost().toLowerCase(Locale.ROOT);
        boolean allowed=request.allowedDomains().stream().map(d->d.toLowerCase(Locale.ROOT)).anyMatch(d->host.equals(d)||host.endsWith("."+d));
        return allowed?UrlFilter.Decision.allow():UrlFilter.Decision.reject(CrawlErrorCode.DOMAIN_NOT_ALLOWED,"Domain is not allowed");
    }
}
