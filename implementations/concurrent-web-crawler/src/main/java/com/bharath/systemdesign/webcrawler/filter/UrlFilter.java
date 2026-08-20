package com.bharath.systemdesign.webcrawler.filter;
import com.bharath.systemdesign.webcrawler.domain.*;
import java.net.URI;
public interface UrlFilter {
    Decision evaluate(URI uri, int depth, CrawlRequest request);
    record Decision(boolean allowed, CrawlErrorCode errorCode, String message) {
        public static Decision allow() { return new Decision(true, null, null); }
        public static Decision reject(CrawlErrorCode code, String message) { return new Decision(false, code, message); }
    }
}
