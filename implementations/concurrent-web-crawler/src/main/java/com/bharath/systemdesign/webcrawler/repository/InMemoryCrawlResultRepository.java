package com.bharath.systemdesign.webcrawler.repository;
import com.bharath.systemdesign.webcrawler.domain.*;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.util.concurrent.*;
@Repository
public class InMemoryCrawlResultRepository implements CrawlResultRepository {
    private final ConcurrentMap<UUID, CopyOnWriteArrayList<Sequenced>> results = new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID, java.util.concurrent.atomic.AtomicLong> sequences = new ConcurrentHashMap<>();
    public void save(UUID id, CrawlResult result) { long sequence=sequences.computeIfAbsent(id,k->new java.util.concurrent.atomic.AtomicLong()).getAndIncrement(); results.computeIfAbsent(id,k->new CopyOnWriteArrayList<>()).add(new Sequenced(sequence,result)); }
    public PaginatedResponse<CrawlResult> findByJobId(UUID id, int page, int size) {
        List<Sequenced> all = new ArrayList<>(results.getOrDefault(id,new CopyOnWriteArrayList<>()));
        all.sort(Comparator.comparing((Sequenced s)->s.result.crawledAt()).thenComparingLong(Sequenced::sequence));
        int from=Math.min(page*size,all.size()), to=Math.min(from+size,all.size());
        List<CrawlResult> items=all.subList(from,to).stream().map(Sequenced::result).toList();
        int totalPages=all.isEmpty()?0:(all.size()+size-1)/size;
        return new PaginatedResponse<>(page,size,all.size(),totalPages,page+1<totalPages,items);
    }
    public long count(UUID id) { return results.getOrDefault(id,new CopyOnWriteArrayList<>()).size(); }
    private record Sequenced(long sequence, CrawlResult result) {}
}
