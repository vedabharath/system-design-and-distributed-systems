package com.bharath.systemdesign.webcrawler.service;
import com.bharath.systemdesign.webcrawler.domain.*;
import java.util.UUID;
public interface CrawlerService {
    CrawlSubmissionResponse submit(CrawlRequest request);
    CrawlJobSnapshot status(UUID jobId);
    PaginatedResponse<CrawlResult> results(UUID jobId, int page, int size);
    CrawlJobSnapshot cancel(UUID jobId);
}
