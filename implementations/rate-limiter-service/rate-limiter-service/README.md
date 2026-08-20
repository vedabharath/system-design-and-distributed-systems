# Distributed Rate Limiter Service

A production-grade distributed rate limiting service built with **Java 21**, **Spring Boot 3**, and **Redis**. Implements the **Token Bucket algorithm** for smooth, burst-tolerant rate limiting across distributed systems.

## Table of Contents

- [Architecture Overview (HLD)](#architecture-overview-hld)
- [Token Bucket Algorithm](#token-bucket-algorithm)
- [Redis Coordination](#redis-coordination)
- [Edge Limiter vs Global Limiter](#edge-limiter-vs-global-limiter)
- [API Reference](#api-reference)
- [Configuration](#configuration)
- [Running the Service](#running-the-service)
- [Load Testing](#load-testing)
- [Scaling Strategy](#scaling-strategy)
- [Monitoring & Metrics](#monitoring--metrics)

---

## Architecture Overview (HLD)

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                              CLIENT REQUESTS                                 │
│                    (API Gateway / Service Mesh / Direct)                     │
└──────────────────────────────────┬──────────────────────────────────────────┘
                                   │
                                   ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                         LOAD BALANCER                                        │
│                    (Round Robin / Least Connections)                         │
└──────────────────────────────────┬──────────────────────────────────────────┘
                                   │
        ┌──────────────────────────┼──────────────────────────┐
        │                          │                          │
        ▼                          ▼                          ▼
┌───────────────┐          ┌───────────────┐          ┌───────────────┐
│  Rate Limiter │          │  Rate Limiter │          │  Rate Limiter │
│   Instance 1  │          │   Instance 2  │          │   Instance N  │
│               │          │               │          │               │
│ ┌───────────┐ │          │ ┌───────────┐ │          │ ┌───────────┐ │
│ │Local Burst│ │          │ │Local Burst│ │          │ │Local Burst│ │
│ │   Cache   │ │          │ │   Cache   │ │          │ │   Cache   │ │
│ │ (Caffeine)│ │          │ │ (Caffeine)│ │          │ │ (Caffeine)│ │
│ └───────────┘ │          │ └───────────┘ │          │ └───────────┘ │
└───────┬───────┘          └───────┬───────┘          └───────┬───────┘
        │                          │                          │
        └──────────────────────────┼──────────────────────────┘
                                   │
                                   ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                              REDIS CLUSTER                                   │
│                                                                              │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │                         Token Bucket State                           │   │
│  │                                                                      │   │
│  │   Key: rate_limit:{api_key}                                         │   │
│  │   Value: { tokens: 42, last_refill_ms: 1710672000000 }              │   │
│  │   TTL: 120 seconds (2x window)                                       │   │
│  │                                                                      │   │
│  │   Lua Script: Atomic refill + consume + return                       │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                                                              │
│  Master ──► Replica ──► Replica                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

### Component Responsibilities

| Component | Responsibility |
|-----------|----------------|
| **RateLimiterController** | REST API endpoints, request validation, response formatting |
| **RateLimiterService** | Orchestrates Redis + burst cache, applies business logic |
| **TokenBucketAlgorithm** | Pure algorithm implementation, token math calculations |
| **RedisRateLimiterRepository** | Redis operations, Lua script execution, metrics |
| **LocalBurstCache** | In-memory burst handling via Caffeine cache |
| **RateLimitConfig** | Configuration properties, default values |

---

## Token Bucket Algorithm

### How It Works

The Token Bucket algorithm is like a bucket that holds tokens:

```
┌─────────────────────────────────────┐
│         TOKEN BUCKET                │
│                                     │
│   Capacity: 100 tokens              │
│   ┌─────────────────────────────┐   │
│   │ ● ● ● ● ● ● ● ● ● ●         │   │
│   │ ● ● ● ● ● ● ● ● ● ●         │   │
│   │ ● ● ● ● ● ● ● ● ● ●         │   │
│   │ ● ● ● ● ● ● ● ● ● ●         │   │ ◄── 42 tokens remaining
│   │ ● ●                         │   │
│   └─────────────────────────────┘   │
│                                     │
│   Refill Rate: 1.67 tokens/sec      │
│   (100 tokens / 60 seconds)         │
│                                     │
│         ▲                           │
│         │ Tokens refill over time   │
│         │                           │
└─────────────────────────────────────┘
```

### Algorithm Steps

1. **Calculate Elapsed Time**: Time since last refill
2. **Refill Tokens**: Add `elapsed × refillRate` tokens
3. **Cap at Maximum**: `tokens = min(tokens, maxCapacity)`
4. **Check Availability**: Is `tokens >= requested`?
5. **Consume or Deny**: Decrement if allowed, deny otherwise

### Token Math

```
Refill Rate = maxTokens / windowSeconds
            = 100 / 60
            = 1.67 tokens/second

Tokens to Add = elapsedSeconds × refillRate
              = 30 seconds × 1.67
              = 50 tokens

Time to Refill = tokensNeeded / refillRate
               = 50 / 1.67
               = 30 seconds
```

### Why Token Bucket?

| Algorithm | Pros | Cons |
|-----------|------|------|
| **Token Bucket** ✓ | Smooth rate, allows bursts, intuitive | Slightly more complex |
| Fixed Window | Simple to implement | Thundering herd at boundaries |
| Sliding Window Log | Precise | Memory-intensive |
| Leaky Bucket | Constant rate | No burst handling |

---

## Redis Coordination

### Why Redis?

1. **Distributed State**: All service instances share one truth
2. **Atomic Operations**: Lua scripts prevent race conditions
3. **High Performance**: Sub-millisecond latency
4. **Auto-Cleanup**: TTL removes stale entries

### Race Condition Prevention

**Without Lua (BROKEN):**
```
Instance A: READ tokens=10
Instance B: READ tokens=10
Instance A: tokens=9, WRITE
Instance B: tokens=9, WRITE  ← Lost update!
```

**With Lua (CORRECT):**
```lua
-- Entire operation is atomic
local tokens = redis.call('HGET', key, 'tokens')
tokens = tokens - 1
redis.call('HSET', key, 'tokens', tokens)
return tokens
-- No other command can interrupt
```

### Redis Data Model

```
Key:     rate_limit:user123
Type:    HASH
Fields:
  - tokens:         42.5
  - last_refill_ms: 1710672000000
TTL:     120 seconds
```

---

## Edge Limiter vs Global Limiter

### Global Limiter (Redis)

```
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│  Instance 1 │     │  Instance 2 │     │  Instance 3 │
└──────┬──────┘     └──────┬──────┘     └──────┬──────┘
       │                   │                   │
       └───────────────────┼───────────────────┘
                           │
                           ▼
                    ┌─────────────┐
                    │    REDIS    │
                    │ (100 total) │
                    └─────────────┘

✓ Accurate: Exactly 100 requests allowed
✗ Latency: Network round-trip for every check
```

### Edge Limiter (Local Cache)

```
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│  Instance 1 │     │  Instance 2 │     │  Instance 3 │
│ (33 local)  │     │ (33 local)  │     │ (34 local)  │
└─────────────┘     └─────────────┘     └─────────────┘

✓ Fast: No network calls
✗ Inaccurate: Up to 3x limit (33+33+34=100 per instance)
```

### Hybrid Approach (This Service)

```
┌───────────────────────────────────────────────────────────┐
│                       REQUEST                             │
└───────────────────────────┬───────────────────────────────┘
                            │
                            ▼
            ┌───────────────────────────────┐
            │   1. Check Redis (Global)     │
            │      100 tokens/minute        │
            └───────────────┬───────────────┘
                            │
              ┌─────────────┴─────────────┐
              │                           │
         [ALLOWED]                   [DENIED]
              │                           │
              ▼                           ▼
         ┌─────────┐        ┌─────────────────────────┐
         │ RETURN  │        │ 2. Check Burst Cache    │
         │ SUCCESS │        │    20 extra tokens      │
         └─────────┘        │    (local, per-instance)│
                            └───────────┬─────────────┘
                                        │
                          ┌─────────────┴─────────────┐
                          │                           │
                     [BURST OK]                  [EXHAUSTED]
                          │                           │
                          ▼                           ▼
                    ┌─────────┐                 ┌─────────┐
                    │ RETURN  │                 │ RETURN  │
                    │ SUCCESS │                 │  DENY   │
                    └─────────┘                 └─────────┘
```

**Benefits:**
- **Accuracy**: Redis ensures global limit (100/min)
- **Burst Tolerance**: Local cache allows spikes (20 extra)
- **Resilience**: Burst cache works if Redis is slow

---

## API Reference

### Check Rate Limit

```http
POST /rate-limit/check
Content-Type: application/json

{
  "key": "user123",
  "limit": 100,           // optional, overrides default
  "windowSeconds": 60,    // optional, overrides default
  "tokensToConsume": 1    // optional, default 1
}
```

**Response (Allowed):**
```json
HTTP/1.1 200 OK
X-RateLimit-Limit: 100
X-RateLimit-Remaining: 42
X-RateLimit-Reset: 1710672000000

{
  "allowed": true,
  "remainingTokens": 42,
  "resetTime": 1710672000000,
  "limit": 100,
  "windowSeconds": 60
}
```

**Response (Denied):**
```json
HTTP/1.1 429 Too Many Requests
X-RateLimit-Limit: 100
X-RateLimit-Remaining: 0
X-RateLimit-Reset: 1710672030000

{
  "allowed": false,
  "remainingTokens": 0,
  "resetTime": 1710672030000,
  "limit": 100,
  "windowSeconds": 60
}
```

### Get Status

```http
GET /rate-limit/status/{key}
```

### Reset Rate Limit

```http
DELETE /rate-limit/reset/{key}
```

---

## Configuration

### application.yml

```yaml
rate-limit:
  default-limit: 100          # Requests per window
  window-seconds: 60          # Window duration
  burst-limit: 20             # Extra burst tokens
  key-prefix: "rate_limit:"   # Redis key prefix
  burst-cache-enabled: true   # Enable local cache
  burst-cache-ttl-seconds: 10 # Burst cache TTL

spring:
  data:
    redis:
      host: localhost
      port: 6379
      timeout: 2000ms
```

### Environment Variables

| Variable | Description | Default |
|----------|-------------|---------|
| `RATE_LIMIT_DEFAULT_LIMIT` | Requests per window | 100 |
| `RATE_LIMIT_WINDOW_SECONDS` | Window duration | 60 |
| `RATE_LIMIT_BURST_LIMIT` | Burst allowance | 20 |
| `SPRING_DATA_REDIS_HOST` | Redis host | localhost |
| `SPRING_DATA_REDIS_PORT` | Redis port | 6379 |

---

## Running the Service

### Prerequisites

- Java 21+
- Maven 3.8+
- Redis 6+

### Local Development

```bash
# Start Redis
docker run -d -p 6379:6379 redis:7-alpine

# Build and run
mvn clean package
java -jar target/rate-limiter-service-1.0.0.jar
```

### Docker Compose

```yaml
version: '3.8'
services:
  rate-limiter:
    build: .
    ports:
      - "8080:8080"
    environment:
      - SPRING_DATA_REDIS_HOST=redis
    depends_on:
      - redis
  
  redis:
    image: redis:7-alpine
    ports:
      - "6379:6379"
```

---

## Load Testing

### Run Load Tests

```bash
# Run with load test profile
java -jar target/rate-limiter-service-1.0.0.jar --spring.profiles.active=loadtest
```

### Test Scenarios

1. **Concurrent Burst Test**: 1000 simultaneous requests
2. **Multi-Key Test**: 10 users × 150 requests each
3. **Sustained Rate Test**: 5 req/sec for 10 seconds

### Expected Results

```
Test: Concurrent Burst Test
Total Requests: 1000
Allowed: 120 (12.0%)      ← 100 Redis + 20 burst
Denied: 880 (88.0%)
Latency - P50: 2ms, P95: 8ms, P99: 15ms
```

---

## Scaling Strategy

### Horizontal Scaling

```
                    ┌─────────────────────────┐
                    │     Load Balancer       │
                    └───────────┬─────────────┘
                                │
        ┌───────────────────────┼───────────────────────┐
        │           │           │           │           │
        ▼           ▼           ▼           ▼           ▼
    ┌───────┐   ┌───────┐   ┌───────┐   ┌───────┐   ┌───────┐
    │ Pod 1 │   │ Pod 2 │   │ Pod 3 │   │ Pod 4 │   │ Pod 5 │
    └───┬───┘   └───┬───┘   └───┬───┘   └───┬───┘   └───┬───┘
        │           │           │           │           │
        └───────────┴───────────┴───────────┴───────────┘
                                │
                                ▼
                    ┌─────────────────────────┐
                    │    Redis Cluster        │
                    │  (Sharded by key hash)  │
                    └─────────────────────────┘
```

### Capacity Planning

| Metric | Value | Notes |
|--------|-------|-------|
| **Requests/sec** | 100,000+ | Per Redis instance |
| **Latency (P99)** | < 10ms | With connection pooling |
| **Memory/key** | ~100 bytes | HASH with 2 fields |
| **Keys supported** | 10M+ | Per GB Redis memory |

### High Availability

1. **Redis Sentinel**: Automatic failover
2. **Redis Cluster**: Sharding for scale
3. **Read Replicas**: For status endpoints
4. **Multi-AZ**: Geographic distribution

---

## Monitoring & Metrics

### Prometheus Metrics

| Metric | Type | Description |
|--------|------|-------------|
| `rate_limiter.check.duration` | Timer | Rate limit check latency |
| `rate_limiter.decision{result}` | Counter | Decisions by result |
| `rate_limiter.redis.operation` | Timer | Redis operation latency |
| `rate_limiter.burst.hit` | Counter | Burst cache hits |

### Grafana Dashboard

```
┌────────────────────────────────────────────────────────────┐
│                   Rate Limiter Dashboard                    │
├────────────────────────────────────────────────────────────┤
│  ┌─────────────────┐  ┌─────────────────┐  ┌────────────┐  │
│  │ Requests/sec    │  │ Allow Rate      │  │ P99 Latency│  │
│  │     12,345      │  │     94.2%       │  │    4.2ms   │  │
│  └─────────────────┘  └─────────────────┘  └────────────┘  │
│                                                             │
│  ┌──────────────────────────────────────────────────────┐  │
│  │                  Decisions Over Time                  │  │
│  │  ████████████████░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░  │  │
│  │  ■ Allowed  ■ Burst Allowed  ■ Denied                │  │
│  └──────────────────────────────────────────────────────┘  │
└────────────────────────────────────────────────────────────┘
```

### Health Endpoints

```bash
# Health check
curl http://localhost:8080/actuator/health

# Prometheus metrics
curl http://localhost:8080/actuator/prometheus

# Rate limiter specific
curl http://localhost:8080/rate-limit/health
```

---

## Project Structure

```
rate-limiter-service/
├── src/main/java/com/ratelimiter/
│   ├── RateLimiterApplication.java
│   ├── controller/
│   │   └── RateLimiterController.java
│   ├── service/
│   │   └── RateLimiterService.java
│   ├── algorithm/
│   │   └── TokenBucketAlgorithm.java
│   ├── repository/
│   │   └── RedisRateLimiterRepository.java
│   ├── redis/
│   │   └── LocalBurstCache.java
│   ├── config/
│   │   ├── RateLimitConfig.java
│   │   └── RedisConfig.java
│   ├── model/
│   │   ├── RateLimitRequest.java
│   │   ├── RateLimitResponse.java
│   │   └── TokenBucket.java
│   └── loadtest/
│       └── LoadTestRunner.java
├── src/main/resources/
│   ├── application.yml
│   └── scripts/
│       └── token_bucket.lua
├── src/test/java/com/ratelimiter/
│   ├── algorithm/
│   │   └── TokenBucketAlgorithmTest.java
│   └── service/
│       └── RateLimiterServiceTest.java
├── pom.xml
└── README.md
```

---

## License

MIT License - See LICENSE file for details.

