package com.bharath.systemdesign.webcrawler.fetch;
import com.bharath.systemdesign.webcrawler.domain.*;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.*;
import java.net.URI;
import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.*;
class JavaHttpPageFetcherTest {
    private WireMockServer server;private final JavaHttpPageFetcher fetcher=new JavaHttpPageFetcher();
    @BeforeEach void start(){server=new WireMockServer(0);server.start();}
    @AfterEach void stop(){server.stop();}
    @Test void followsRedirectAndReturnsFinalUri(){server.stubFor(get("/from").willReturn(aResponse().withStatus(302).withHeader("Location","/to")));server.stubFor(get("/to").willReturn(html("ok")));var r=fetch("/from",100);assertThat(r.successful()).isTrue();assertThat(r.finalUri().getPath()).isEqualTo("/to");}
    @Test void rejectsDeclaredOversizedResponse(){server.stubFor(get("/big").willReturn(aResponse().withHeader("Content-Type","text/html").withHeader("Content-Length","1000").withBody("small")));assertThat(fetch("/big",10).errorCode()).isEqualTo(CrawlErrorCode.RESPONSE_TOO_LARGE);}
    @Test void rejectsStreamThatExceedsLimit(){server.stubFor(get("/stream").willReturn(html("01234567890123456789")));assertThat(fetch("/stream",10).errorCode()).isEqualTo(CrawlErrorCode.RESPONSE_TOO_LARGE);}
    private static com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder html(String body){return aResponse().withStatus(200).withHeader("Content-Type","text/html").withBody(body);}
    private FetchResult fetch(String path,long max){return fetcher.fetch(URI.create(server.baseUrl()+path),new FetchOptions(true,2,max,"test"));}
}
