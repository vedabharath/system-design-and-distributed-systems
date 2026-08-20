package com.bharath.systemdesign.webcrawler.repository;
import com.bharath.systemdesign.webcrawler.domain.CrawlResult;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
class InMemoryCrawlResultRepositoryTest {
    @Test void paginatesInStableCrawlTimeAndInsertionOrder(){var repo=new InMemoryCrawlResultRepository();UUID id=UUID.randomUUID();Instant now=Instant.now();repo.save(id,result("b",now));repo.save(id,result("a",now.minusSeconds(1)));repo.save(id,result("c",now));var page=repo.findByJobId(id,0,2);assertThat(page.totalElements()).isEqualTo(3);assertThat(page.totalPages()).isEqualTo(2);assertThat(page.hasNext()).isTrue();assertThat(page.items()).extracting(CrawlResult::requestedUrl).containsExactly("a","b");assertThat(repo.findByJobId(id,1,2).items()).extracting(CrawlResult::requestedUrl).containsExactly("c");}
    private CrawlResult result(String url,Instant at){return new CrawlResult(url,url,null,0,200,"text/html","",List.of(),List.of(),1,1,at,null,null);}
}
