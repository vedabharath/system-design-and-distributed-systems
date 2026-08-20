package com.bharath.systemdesign.webcrawler.normalize;
import org.springframework.stereotype.Component;
import java.net.*;
import java.util.Locale;
@Component
public class DefaultUrlNormalizer implements UrlNormalizer {
    private final QueryParameterCanonicalizer queryCanonicalizer;
    public DefaultUrlNormalizer(QueryParameterCanonicalizer queryCanonicalizer) { this.queryCanonicalizer=queryCanonicalizer; }
    public URI normalize(String url) { try { return normalize(URI.create(url.trim())); } catch (RuntimeException e) { throw new IllegalArgumentException("Invalid URL",e); } }
    public URI normalize(URI input) {
        if (input==null) throw new IllegalArgumentException("URL is required");
        String scheme=input.getScheme()==null?null:input.getScheme().toLowerCase(Locale.ROOT);
        if (!"http".equals(scheme) && !"https".equals(scheme)) throw new IllegalArgumentException("Unsupported URL scheme");
        String host=input.getHost(); if (host==null || host.isBlank()) throw new IllegalArgumentException("URL must contain a host");
        host=host.toLowerCase(Locale.ROOT); int port=input.getPort();
        if (("http".equals(scheme)&&port==80)||("https".equals(scheme)&&port==443)) port=-1;
        String path=(input.getRawPath()==null||input.getRawPath().isEmpty())?"/":input.getRawPath();
        try { return new URI(scheme,input.getRawUserInfo(),host,port,path,queryCanonicalizer.canonicalize(input.getRawQuery()),null).normalize(); }
        catch (URISyntaxException e) { throw new IllegalArgumentException("Invalid URL",e); }
    }
}
