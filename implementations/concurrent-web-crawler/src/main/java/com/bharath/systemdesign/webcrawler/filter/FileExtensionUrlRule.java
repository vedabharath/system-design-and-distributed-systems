package com.bharath.systemdesign.webcrawler.filter;
import com.bharath.systemdesign.webcrawler.domain.*;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.util.Set;
@Component
class FileExtensionUrlRule implements UrlRule {
    private static final Set<String> REJECTED=Set.of(".zip",".exe",".dmg",".iso",".mp4",".mp3",".avi");
    public UrlFilter.Decision evaluate(URI uri,int depth,CrawlRequest request){String p=uri.getPath().toLowerCase(); return REJECTED.stream().anyMatch(p::endsWith)?UrlFilter.Decision.reject(CrawlErrorCode.UNSUPPORTED_CONTENT_TYPE,"File extension is not crawlable"):UrlFilter.Decision.allow();}
}
