package com.bharath.systemdesign.webcrawler.parser;
import com.bharath.systemdesign.webcrawler.domain.ParsedPage;
import java.net.URI;
public interface ContentParser { boolean supports(String contentType); ParsedPage parse(byte[] body, URI baseUri, boolean extractImages); }
