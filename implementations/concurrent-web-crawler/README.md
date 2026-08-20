# Concurrent Web Crawler

A complete Java 21/Spring Boot implementation of an asynchronous, bounded, single-process web crawler. It is designed as an Amazon-style low-level-design exercise: the public contracts are interface-driven, job state is isolated, failure semantics are explicit, and concurrency invariants are executable rather than pseudocode.

## Requirements and behavior

Each job accepts one or more HTTP(S) seeds plus depth, page, worker, domain, response-size, timeout, retry, queue, and per-domain rate/concurrency limits. The crawler resolves redirects and relative URLs, parses HTML with Jsoup, extracts links and optional images, atomically deduplicates normalized URLs, retries transient failures, supports cancellation, and exposes status and paginated results.

States are `QUEUED`, `RUNNING`, `COMPLETED`, `PARTIALLY_COMPLETED`, `FAILED`, and `CANCELLED`. Permanent page failures and truncation are partial completion; `FAILED` is reserved for an unrecoverable coordinator failure. Cancellation is terminal and preserves results already stored.

## Architecture and class responsibilities

The application is a modular producer-consumer design under `com.bharath.systemdesign.webcrawler`:

- `api`: controllers, immutable response DTOs, validation, and structured exception mapping.
- `service`: `CrawlerService`, coordinator, and page processor orchestration.
- `scheduler`: normalization, filtering, page-slot reservation, atomic deduplication, bounded enqueue, rollback, and delayed scheduling.
- `worker`: long-running ready-queue consumers and one delayed-task dispatcher per job.
- `fetch`: Java `HttpClient`, redirect policy, timeouts, headers, latency, and bounded streaming.
- `parser`: extensible `ParserRegistry` and Jsoup HTML parser.
- `normalize` / `filter`: canonical URL identity and composable scheme/domain/depth/robots/file rules.
- `retry` / `ratelimit`: exponential backoff, `Retry-After`, jitter, next-permit-time pacing, and domain semaphores.
- `repository` / `metrics`: thread-safe in-memory jobs, stably ordered results, and counters.
- `domain.CrawlContext`: all mutable state owned by exactly one job.
- `lifecycle`: quiescence detection and safe application shutdown.

All Spring dependencies use constructor injection. API models are separate from internal mutable state; no persistence or external queue is required.

## Runtime and concurrency flow

1. The service validates the request against global limits and creates a job.
2. The coordinator creates its bounded `ArrayBlockingQueue`, `DelayQueue`, visited set, rate limiter, fixed worker pool, and one retry dispatcher.
3. The scheduler normalizes and filters each seed. It atomically adds its normalized key, reserves a page slot with CAS, and performs a bounded queue offer.
4. Workers poll without busy-waiting. A domain permit either allows fetching or moves the same task to the delay queue without consuming another page slot.
5. The processor fetches, parses, stores a terminal result, and schedules discovered links. Transient failures are reissued as the next attempt through the delay queue.
6. The completion tracker transitions the job only after all work is quiescent.

### Deduplication and page limits

The job-local concurrent set uses `visitedUrls.add(normalizedUrl)` as the single atomic decision; there is no `contains`/`add` race. Scheme and host are lowercased, fragments and default ports are removed, dot segments are normalized, empty paths become `/`, and queries pass through `QueryParameterCanonicalizer`. The default canonicalizer preserves queries; replacing that bean enables sorting or tracking-parameter removal.

Page reservations use CAS and can never exceed `maxPages`. A failed reservation removes the tentative visited key. Queue insertion failure rolls back the reservation, outstanding count, and visited key. Retries and rate delays retain the original reservation. Redirect targets are filtered and added atomically to the visited set so a later discovery cannot create another page fetch.

### Completion detection

An empty ready queue alone is never sufficient. `outstandingTasks` spans ready, delayed, dispatcher-transfer, and in-flight states, while the completion check also requires both queues empty, zero in-flight work, zero active scheduling operations, and zero delayed dispatches. `completionTriggered` makes the transition single-winner. A worker can therefore empty the queue, remain in flight, discover children, and enqueue them without premature completion. `CANCELLED` is checked before and during transition and is never overwritten.

### Retries

The initial request is attempt 1; `maxRetries=3` permits attempts 1 through 4. I/O failures, timeouts, 429, 500, 502, 503, and 504 are retried. Other 4xx/3xx responses, invalid URLs, rejected domains, unsupported content, parsing failures, and oversized responses are permanent. Backoff is exponential, capped, optionally jittered, and overridden by a valid `Retry-After` value (also capped). Workers never sleep for retries.

### Rate limiting and backpressure

Each domain has a fair semaphore for `maxConcurrentRequestsPerDomain` and an atomic next-permit timestamp for `requestsPerSecondPerDomain`. A task that cannot obtain either condition is delayed rather than dropped or held by a sleeping worker.

The ready queue is bounded. Child discovery uses a short bounded offer so a fixed worker pool cannot deadlock filling the queue it consumes. On saturation, the scheduler rolls back the rejected URL, marks `QUEUE_CAPACITY_REACHED`, stops accepting further discoveries, and safely drains already accepted work to `PARTIALLY_COMPLETED`.

### Cancellation and shutdown

Cancellation atomically sets the terminal state, stops discovery and delayed dispatch, clears pending ready/delayed work, interrupts idle/in-flight workers, shuts down both job executors, stamps `completedAt`, and retains stored results. `@PreDestroy` cancels every non-terminal job during application shutdown. Fetch interruption restores the thread interrupt flag.

## REST API

| Method | Path | Result |
|---|---|---|
| `POST` | `/api/v1/crawl-jobs` | `202` with job/status/results URLs |
| `GET` | `/api/v1/crawl-jobs/{jobId}` | counters, queue/in-flight state, timestamps, and errors |
| `GET` | `/api/v1/crawl-jobs/{jobId}/results?page=0&size=50` | stable paginated results (`size` max 500) |
| `POST` | `/api/v1/crawl-jobs/{jobId}/cancel` | `202` and cancelled snapshot |
| `GET` | `/api/v1/health` | `{"status":"UP"}` |

Validation and unknown jobs return a structured JSON error with timestamp, HTTP status, safe message, and field details. Stack traces and response bodies are not exposed or logged.

## Build, test, and run

Prerequisites: JDK 21 and Maven 3.9+.

```bash
cd implementations/concurrent-web-crawler
mvn clean test
mvn spring-boot:run
```

Tests use JUnit 5, Mockito, Spring Boot Test/MockMvc, Awaitility, latches/barriers, and random-port WireMock. They never contact a public website.

## Examples

Submit a local crawl:

```bash
curl -i -X POST http://localhost:8080/api/v1/crawl-jobs \
  -H "Content-Type: application/json" \
  -d '{"seedUrls":["http://localhost:9090/"],"maxDepth":3,"maxPages":1000,"workerCount":10,"allowedDomains":["localhost"],"extractImages":true,"followRedirects":true,"requestTimeoutSeconds":10,"maxRetries":3,"queueCapacity":5000,"requestsPerSecondPerDomain":5,"maxConcurrentRequestsPerDomain":3,"maxResponseBytes":5242880,"retryInitialDelayMillis":100,"retryMaxDelayMillis":5000,"retryJitterEnabled":true}'
```

```bash
curl http://localhost:8080/api/v1/crawl-jobs/REPLACE_JOB_ID
curl "http://localhost:8080/api/v1/crawl-jobs/REPLACE_JOB_ID/results?page=0&size=50"
curl -i -X POST http://localhost:8080/api/v1/crawl-jobs/REPLACE_JOB_ID/cancel
curl http://localhost:8080/api/v1/health
```

Submission response:

```json
{"jobId":"6dd6cd50-5e75-4fc8-9c35-bbeccfe9cb25","status":"RUNNING","statusUrl":"/api/v1/crawl-jobs/6dd6cd50-5e75-4fc8-9c35-bbeccfe9cb25","resultsUrl":"/api/v1/crawl-jobs/6dd6cd50-5e75-4fc8-9c35-bbeccfe9cb25/results"}
```

Paginated response shape:

```json
{"page":0,"size":50,"totalElements":1,"totalPages":1,"hasNext":false,"items":[{"requestedUrl":"http://localhost:9090/","finalUrl":"http://localhost:9090/","depth":0,"statusCode":200,"contentType":"text/html","title":"Home","extractedLinks":[],"imageUrls":[],"attemptCount":1,"fetchLatencyMillis":12,"crawledAt":"2026-08-06T12:00:00Z","errorCode":null,"errorMessage":null}]}
```

## Robots policy

`RobotsPolicy` is invoked by the scheduling filter, but the initial implementation deliberately allows all URLs. Production support would fetch `/robots.txt` once per scheme/host, parse user-agent rules, cache them with expiry, coalesce concurrent cache misses, fail according to an explicit policy, and feed crawl-delay into the domain limiter.

## Known limitations

- In-memory state is lost after restart; deduplication is process-local and the crawler is not multi-instance safe.
- URL canonicalization cannot prove semantic equality. The default query policy preserves order and all meaningful parameters.
- `robots.txt` support is simplified to allow-all.
- Retries provide at-least-once fetch attempts, so a transport ambiguity may fetch a page again.
- HTML decoding currently assumes UTF-8 rather than resolving every HTTP/meta charset combination.
- Results and visited keys remain in memory for the process lifetime; production needs retention/eviction.

## Distributed evolution

At scale, split admission/scheduling from stateless workers. Kafka, SQS, or RabbitMQ can carry ready/delayed work; a scheduler service can own retries and fairness. Persist crawl jobs and a URL registry with a unique `(jobId, normalizedUrl)` database constraint. Store page bodies/results in object storage, route exhausted work to a dead-letter queue, use distributed per-domain rate limiting, and run multiple worker instances. Micrometer and Prometheus should replace the in-memory metrics collector, with queue age, fetch latency, domain throttling, retry, and terminal-state dashboards.
