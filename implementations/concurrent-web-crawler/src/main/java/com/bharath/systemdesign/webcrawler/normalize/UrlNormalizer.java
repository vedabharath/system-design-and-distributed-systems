package com.bharath.systemdesign.webcrawler.normalize;
import java.net.URI;
public interface UrlNormalizer { URI normalize(String url); URI normalize(URI uri); }
