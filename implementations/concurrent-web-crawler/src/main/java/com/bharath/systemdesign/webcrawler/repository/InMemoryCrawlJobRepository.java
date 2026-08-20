package com.bharath.systemdesign.webcrawler.repository;
import com.bharath.systemdesign.webcrawler.domain.CrawlJob;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
@Repository
public class InMemoryCrawlJobRepository implements CrawlJobRepository {
    private final Map<UUID,CrawlJob> jobs = new ConcurrentHashMap<>();
    public CrawlJob save(CrawlJob job) { jobs.put(job.jobId(), job); return job; }
    public CrawlJob update(CrawlJob job) { jobs.compute(job.jobId(),(id,existing)->job); return job; }
    public Optional<CrawlJob> findById(UUID id) { return Optional.ofNullable(jobs.get(id)); }
    public Collection<CrawlJob> findAll() { return List.copyOf(jobs.values()); }
}
