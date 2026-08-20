package com.bharath.systemdesign.webcrawler.domain;
import java.net.URI;
import java.util.List;
import java.util.Map;
public record FetchResult(URI finalUri, int statusCode, Map<String,List<String>> headers, String contentType,
                          byte[] body, long latencyMillis, CrawlErrorCode errorCode, String errorMessage) {
    public FetchResult { headers = headers == null ? Map.of() : Map.copyOf(headers); body = body == null ? new byte[0] : body.clone(); }
    @Override public byte[] body() { return body.clone(); }
    public boolean successful() { return errorCode == null && statusCode >= 200 && statusCode < 300; }
}
