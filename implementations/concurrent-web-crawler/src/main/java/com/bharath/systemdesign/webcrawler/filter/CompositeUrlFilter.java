package com.bharath.systemdesign.webcrawler.filter;
import com.bharath.systemdesign.webcrawler.domain.CrawlRequest;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.util.List;
@Component
public class CompositeUrlFilter implements UrlFilter {
    private final List<UrlRule> rules; CompositeUrlFilter(List<UrlRule> rules){this.rules=List.copyOf(rules);}
    public Decision evaluate(URI uri,int depth,CrawlRequest request){for(UrlRule rule:rules){Decision d=rule.evaluate(uri,depth,request);if(!d.allowed())return d;}return Decision.allow();}
}
