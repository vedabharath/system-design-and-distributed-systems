package com.bharath.systemdesign.webcrawler;
import com.bharath.systemdesign.webcrawler.domain.CrawlRequest;
import java.util.List;
public final class TestRequests {
    public static CrawlRequest request(String seed,int depth,int pages,int workers){return new CrawlRequest(List.of(seed),depth,pages,workers,List.of("localhost"),true,true,2,3,100,10_000,workers,1024*1024,10,100,false);}
}
