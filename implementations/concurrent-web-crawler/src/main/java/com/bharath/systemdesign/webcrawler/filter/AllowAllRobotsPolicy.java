package com.bharath.systemdesign.webcrawler.filter;
import org.springframework.stereotype.Component;
import java.net.URI;
@Component
public class AllowAllRobotsPolicy implements RobotsPolicy { public boolean isAllowed(URI uri) { return true; } }
