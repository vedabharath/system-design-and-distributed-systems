package com.bharath.systemdesign.webcrawler.domain;
public record FetchOptions(boolean followRedirects, int timeoutSeconds, long maxResponseBytes, String userAgent) {}
