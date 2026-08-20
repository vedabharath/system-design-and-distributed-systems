package com.bharath.systemdesign.webcrawler.parser;
import com.bharath.systemdesign.webcrawler.domain.ParsedPage;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
@Component
public class JsoupHtmlContentParser implements ContentParser {
    public boolean supports(String type){return type!=null&&(type.toLowerCase().startsWith("text/html")||type.toLowerCase().startsWith("application/xhtml+xml"));}
    public ParsedPage parse(byte[] body,URI baseUri,boolean extractImages){
        Document doc=Jsoup.parse(new String(body,StandardCharsets.UTF_8),baseUri.toString());
        List<URI> links=uris(doc.select("a[href]").eachAttr("abs:href"));
        List<URI> images=extractImages?uris(doc.select("img[src]").eachAttr("abs:src")):List.of();
        return new ParsedPage(doc.title(),links,images);
    }
    private List<URI> uris(List<String> values){LinkedHashSet<URI> out=new LinkedHashSet<>();for(String value:values)try{URI u=URI.create(value);if("http".equalsIgnoreCase(u.getScheme())||"https".equalsIgnoreCase(u.getScheme()))out.add(u);}catch(IllegalArgumentException ignored){}return List.copyOf(out);}
}
