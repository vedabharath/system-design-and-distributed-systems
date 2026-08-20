package com.bharath.systemdesign.webcrawler.repository;
import com.bharath.systemdesign.webcrawler.domain.*;
import java.util.UUID;
public interface CrawlResultRepository { void save(UUID jobId, CrawlResult result); PaginatedResponse<CrawlResult> findByJobId(UUID jobId, int page, int size); long count(UUID jobId); }
