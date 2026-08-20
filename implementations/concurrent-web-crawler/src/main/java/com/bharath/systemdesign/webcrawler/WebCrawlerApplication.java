package com.bharath.systemdesign.webcrawler;

import com.bharath.systemdesign.webcrawler.config.CrawlerProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(CrawlerProperties.class)
public class WebCrawlerApplication {
    public static void main(String[] args) { SpringApplication.run(WebCrawlerApplication.class, args); }
}
