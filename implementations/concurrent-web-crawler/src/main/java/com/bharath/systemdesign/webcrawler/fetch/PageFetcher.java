package com.bharath.systemdesign.webcrawler.fetch;
import com.bharath.systemdesign.webcrawler.domain.*;
import java.net.URI;
public interface PageFetcher { FetchResult fetch(URI uri, FetchOptions options); }
