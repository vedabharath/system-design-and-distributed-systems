package com.bharath.systemdesign.webcrawler.repository;
import com.bharath.systemdesign.webcrawler.domain.CrawlJob;
import java.util.*;
public interface CrawlJobRepository { CrawlJob save(CrawlJob job); CrawlJob update(CrawlJob job); Optional<CrawlJob> findById(UUID jobId); Collection<CrawlJob> findAll(); }
