package com.bharath.systemdesign.webcrawler.parser;
import java.util.Optional;
public interface ParserRegistry { Optional<ContentParser> find(String contentType); }
