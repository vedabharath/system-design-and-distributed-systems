package com.bharath.systemdesign.webcrawler.metrics;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;
@Component
public class InMemoryCrawlMetricsCollector implements CrawlMetricsCollector {
    private final ConcurrentMap<UUID,ConcurrentMap<String,LongAdder>> data=new ConcurrentHashMap<>();
    private void inc(UUID id,String name){data.computeIfAbsent(id,k->new ConcurrentHashMap<>()).computeIfAbsent(name,k->new LongAdder()).increment();}
    public void scheduled(UUID id){inc(id,"scheduled");} public void fetched(UUID id){inc(id,"fetched");} public void failed(UUID id){inc(id,"failed");} public void retried(UUID id){inc(id,"retried");}
    public long value(UUID id,String name){LongAdder a=data.getOrDefault(id,new ConcurrentHashMap<>()).get(name);return a==null?0:a.sum();}
}
