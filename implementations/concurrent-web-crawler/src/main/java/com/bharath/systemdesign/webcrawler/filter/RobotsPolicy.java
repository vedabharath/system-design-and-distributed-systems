package com.bharath.systemdesign.webcrawler.filter;
import java.net.URI;
public interface RobotsPolicy { boolean isAllowed(URI uri); }
