package com.bharath.systemdesign.webcrawler.api.exception;
import java.util.UUID;
public class JobNotFoundException extends RuntimeException { public JobNotFoundException(UUID id){super("Crawl job not found: "+id);} }
