package com.bharath.systemdesign.webcrawler.parser;
import org.junit.jupiter.api.Test;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import static org.assertj.core.api.Assertions.*;
class JsoupHtmlContentParserTest {
    private final JsoupHtmlContentParser parser=new JsoupHtmlContentParser();
    @Test void extractsTitleRelativeLinksImagesAndDeduplicates(){var page=parser.parse("<title>T</title><a href='/a'>a</a><a href='/a#x'>b</a><img src='i.png'>".getBytes(StandardCharsets.UTF_8),URI.create("https://example.com/base/"),true);assertThat(page.title()).isEqualTo("T");assertThat(page.links()).containsExactly(URI.create("https://example.com/a"),URI.create("https://example.com/a#x"));assertThat(page.imageUrls()).containsExactly(URI.create("https://example.com/base/i.png"));}
    @Test void respectsHtmlBaseElement(){var page=parser.parse("<base href='https://cdn.example.com/x/'><a href='p'>".getBytes(StandardCharsets.UTF_8),URI.create("https://example.com/"),false);assertThat(page.links()).containsExactly(URI.create("https://cdn.example.com/x/p"));assertThat(page.imageUrls()).isEmpty();}
    @Test void ignoresMalformedAndUnsupportedLinks(){var page=parser.parse("<a href='javascript:x()'><a href='http://[bad'>".getBytes(StandardCharsets.UTF_8),URI.create("https://example.com"),true);assertThat(page.links()).isEmpty();}
}
