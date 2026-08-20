package com.bharath.systemdesign.webcrawler.api.controller;
import com.bharath.systemdesign.webcrawler.domain.*;
import com.bharath.systemdesign.webcrawler.service.CrawlerService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;
@RestController @RequestMapping("/api/v1/crawl-jobs") @Validated
public class CrawlJobController {
    private final CrawlerService service;public CrawlJobController(CrawlerService service){this.service=service;}
    @PostMapping public ResponseEntity<CrawlSubmissionResponse> submit(@Valid @RequestBody CrawlRequest request){return ResponseEntity.accepted().body(service.submit(request));}
    @GetMapping("/{jobId}") public CrawlJobSnapshot status(@PathVariable UUID jobId){return service.status(jobId);}
    @GetMapping("/{jobId}/results") public PaginatedResponse<CrawlResult> results(@PathVariable UUID jobId,@RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="50") @Min(1) @Max(500) int size){return service.results(jobId,page,size);}
    @PostMapping("/{jobId}/cancel") public ResponseEntity<CrawlJobSnapshot> cancel(@PathVariable UUID jobId){return ResponseEntity.accepted().body(service.cancel(jobId));}
}
