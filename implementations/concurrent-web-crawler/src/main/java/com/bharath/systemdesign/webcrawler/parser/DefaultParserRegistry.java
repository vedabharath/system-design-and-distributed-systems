package com.bharath.systemdesign.webcrawler.parser;
import org.springframework.stereotype.Component;
import java.util.*;
@Component
public class DefaultParserRegistry implements ParserRegistry {
    private final List<ContentParser> parsers; public DefaultParserRegistry(List<ContentParser> parsers){this.parsers=List.copyOf(parsers);}
    public Optional<ContentParser> find(String type){return parsers.stream().filter(p->p.supports(type)).findFirst();}
}
