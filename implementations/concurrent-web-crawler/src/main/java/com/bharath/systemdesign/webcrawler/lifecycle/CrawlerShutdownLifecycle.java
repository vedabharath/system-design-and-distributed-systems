package com.bharath.systemdesign.webcrawler.lifecycle;
import com.bharath.systemdesign.webcrawler.service.CrawlCoordinator;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;
@Component
public class CrawlerShutdownLifecycle {
    private final CrawlCoordinator coordinator;public CrawlerShutdownLifecycle(CrawlCoordinator coordinator){this.coordinator=coordinator;}
    @PreDestroy public void shutdown(){coordinator.shutdownAll();}
}
