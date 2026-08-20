package com.bharath.systemdesign.webcrawler.domain;
import java.net.URI;
import java.util.List;
public record ParsedPage(String title, List<URI> links, List<URI> imageUrls) {
    public ParsedPage { links = List.copyOf(links); imageUrls = List.copyOf(imageUrls); }
}
