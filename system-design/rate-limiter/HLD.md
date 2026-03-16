# Rate Limiter - High Level Design (HLD)

## 1. Problem Statement

Design a distributed rate limiting system that can:
- Throttle requests based on various criteria (user ID, API key, IP address)
- Support high throughput (100K+ requests/second)
- Work across multiple service instances
- Handle traffic spikes gracefully
- Provide real-time feedback to clients

---

## 2. Functional Requirements

| Requirement | Description |
|-------------|-------------|
| **FR-1** | Limit requests per user/API key within a time window |
| **FR-2** | Support configurable rate limits per tier (free, premium, enterprise) |
| **FR-3** | Return remaining quota and reset time in responses |
| **FR-4** | Allow burst traffic within acceptable limits |
| **FR-5** | Support multiple rate limit rules (per-endpoint, per-user, global) |
| **FR-6** | Provide admin API to view/reset rate limits |

## 3. Non-Functional Requirements

| Requirement | Target |
|-------------|--------|
| **Latency** | P99 < 10ms for rate limit check |
| **Throughput** | 100,000+ checks/second per node |
| **Availability** | 99.99% uptime |
| **Consistency** | Eventual consistency acceptable (within 1-2 requests) |
| **Scalability** | Horizontal scaling to handle 10M+ unique keys |

---

## 4. High-Level Architecture

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                                   CLIENTS                                        │
│                     (Mobile Apps, Web Apps, Third-Party APIs)                    │
└─────────────────────────────────────┬───────────────────────────────────────────┘
                                      │
                                      ▼
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              API GATEWAY / CDN                                   │
│                         (Cloudflare, AWS CloudFront)                            │
│                                                                                  │
│  ┌────────────────────────────────────────────────────────────────────────────┐ │
│  │                    EDGE RATE LIMITING (L1)                                  │ │
│  │              - DDoS protection                                              │ │
│  │              - Geographic rate limits                                       │ │
│  │              - Coarse-grained throttling                                    │ │
│  └────────────────────────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────┬───────────────────────────────────────────┘
                                      │
                                      ▼
┌─────────────────────────────────────────────────────────────────────────────────┐
│                            LOAD BALANCER                                         │
│                    (AWS ALB / Nginx / HAProxy)                                  │
│                                                                                  │
│                    Routing: Round Robin / Least Connections                      │
└─────────────────────────────────────┬───────────────────────────────────────────┘
                                      │
        ┌─────────────────────────────┼─────────────────────────────┐
        │                             │                             │
        ▼                             ▼                             ▼
┌───────────────────┐       ┌───────────────────┐       ┌───────────────────┐
│   RATE LIMITER    │       │   RATE LIMITER    │       │   RATE LIMITER    │
│    SERVICE #1     │       │    SERVICE #2     │       │    SERVICE #N     │
│                   │       │                   │       │                   │
│ ┌───────────────┐ │       │ ┌───────────────┐ │       │ ┌───────────────┐ │
│ │  Local Burst  │ │       │ │  Local Burst  │ │       │ │  Local Burst  │ │
│ │    Cache      │ │       │ │    Cache      │ │       │ │    Cache      │ │
│ │  (Caffeine)   │ │       │ │  (Caffeine)   │ │       │ │  (Caffeine)   │ │
│ │   20 tokens   │ │       │ │   20 tokens   │ │       │ │   20 tokens   │ │
│ └───────────────┘ │       │ └───────────────┘ │       │ └───────────────┘ │
│                   │       │                   │       │                   │
│ ┌───────────────┐ │       │ ┌───────────────┐ │       │ ┌───────────────┐ │
│ │ Token Bucket  │ │       │ │ Token Bucket  │ │       │ │ Token Bucket  │ │
│ │  Algorithm    │ │       │ │  Algorithm    │ │       │ │  Algorithm    │ │
│ └───────────────┘ │       │ └───────────────┘ │       │ └───────────────┘ │
└─────────┬─────────┘       └─────────┬─────────┘       └─────────┬─────────┘
          │                           │                           │
          └───────────────────────────┼───────────────────────────┘
                                      │
                                      ▼
┌─────────────────────────────────────────────────────────────────────────────────┐
│                             REDIS CLUSTER                                        │
│                                                                                  │
│  ┌────────────────┐    ┌────────────────┐    ┌────────────────┐                │
│  │   Shard 1      │    │   Shard 2      │    │   Shard 3      │                │
│  │ (Keys: a-f)    │    │ (Keys: g-m)    │    │ (Keys: n-z)    │                │
│  │                │    │                │    │                │                │
│  │ Master ──►     │    │ Master ──►     │    │ Master ──►     │                │
│  │   Replica      │    │   Replica      │    │   Replica      │                │
│  └────────────────┘    └────────────────┘    └────────────────┘                │
│                                                                                  │
│  Data Model:                                                                     │
│  ┌────────────────────────────────────────────────────────────────────────────┐ │
│  │  Key: rate_limit:{user_id}                                                 │ │
│  │  Type: HASH                                                                │ │
│  │  Fields: tokens (float), last_refill_ms (long)                             │ │
│  │  TTL: 2 × window_seconds                                                   │ │
│  └────────────────────────────────────────────────────────────────────────────┘ │
│                                                                                  │
│  Lua Script: Atomic token bucket operations                                      │
└─────────────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
┌─────────────────────────────────────────────────────────────────────────────────┐
│                          OBSERVABILITY STACK                                     │
│                                                                                  │
│   ┌──────────────┐     ┌──────────────┐     ┌──────────────┐                   │
│   │  Prometheus  │────►│   Grafana    │     │   AlertMgr   │                   │
│   │   (Metrics)  │     │ (Dashboards) │     │   (Alerts)   │                   │
│   └──────────────┘     └──────────────┘     └──────────────┘                   │
│                                                                                  │
│   ┌──────────────┐     ┌──────────────┐                                        │
│   │    Jaeger    │     │     ELK      │                                        │
│   │  (Tracing)   │     │   (Logging)  │                                        │
│   └──────────────┘     └──────────────┘                                        │
└─────────────────────────────────────────────────────────────────────────────────┘
```

---

## 5. Algorithm Selection

### Token Bucket Algorithm (Selected ✓)

```
┌─────────────────────────────────────────────┐
│              TOKEN BUCKET                    │
│                                             │
│   Capacity: 100 tokens                      │
│   ┌─────────────────────────────────────┐   │
│   │ ● ● ● ● ● ● ● ● ● ● ● ● ● ● ● ● ●   │   │
│   │ ● ● ● ● ● ● ● ● ● ● ● ● ● ● ● ● ●   │   │
│   │ ● ● ● ● ● ● ● ● ●                   │   │  42 tokens
│   └─────────────────────────────────────┘   │
│                                             │
│   Refill: 1.67 tokens/sec                   │
│           (100 ÷ 60 seconds)                │
│                                             │
│   ▲ Tokens refill continuously              │
│   ▼ Requests consume tokens                 │
└─────────────────────────────────────────────┘
```

### Algorithm Comparison

| Algorithm | Burst Handling | Memory | Accuracy | Complexity |
|-----------|----------------|--------|----------|------------|
| **Token Bucket** ✓ | ✅ Excellent | ✅ Low | ✅ Good | Medium |
| Leaky Bucket | ❌ None | ✅ Low | ✅ Good | Medium |
| Fixed Window | ⚠️ Edge issues | ✅ Low | ⚠️ Can exceed 2x | Low |
| Sliding Window Log | ✅ Good | ❌ High | ✅ Exact | High |
| Sliding Window Counter | ✅ Good | ✅ Low | ⚠️ Approximate | Medium |

**Why Token Bucket?**
1. **Burst-Friendly**: Allows accumulated tokens to be used in bursts
2. **Smooth Rate**: Gradual refill prevents thundering herd
3. **Memory Efficient**: Only 2 fields per key
4. **Industry Standard**: Used by AWS, Google Cloud, Stripe

---

## 6. Rate Limiting Strategies

### 6.1 Multi-Tier Rate Limiting

```
┌─────────────────────────────────────────────────────────────────┐
│                        REQUEST FLOW                             │
└─────────────────────────────────────┬───────────────────────────┘
                                      │
                                      ▼
                    ┌─────────────────────────────────┐
                    │    TIER 1: Global Rate Limit    │
                    │    (1M requests/minute total)   │
                    └─────────────────┬───────────────┘
                                      │
                           ┌──────────┴──────────┐
                           │                     │
                      [ALLOWED]              [DENIED]
                           │                     │
                           ▼                     ▼
              ┌───────────────────────┐    ┌─────────┐
              │ TIER 2: Per-User Limit│    │  429    │
              │ (100 req/min default) │    │ Response│
              └───────────┬───────────┘    └─────────┘
                          │
               ┌──────────┴──────────┐
               │                     │
          [ALLOWED]              [DENIED]
               │                     │
               ▼                     ▼
    ┌─────────────────────┐    ┌─────────┐
    │ TIER 3: Per-Endpoint│    │  429    │
    │ (/api/search: 10/m) │    │ Response│
    └──────────┬──────────┘    └─────────┘
               │
               ▼
        ┌─────────────┐
        │  PROCESS    │
        │  REQUEST    │
        └─────────────┘
```

### 6.2 User Tier Configuration

| Tier | Requests/Min | Burst Limit | Priority |
|------|--------------|-------------|----------|
| **Free** | 60 | 10 | Low |
| **Pro** | 600 | 100 | Medium |
| **Enterprise** | 6000 | 1000 | High |
| **Internal** | Unlimited | - | Highest |

---

## 7. Data Flow

### 7.1 Rate Limit Check Flow

```
┌──────────┐      ┌──────────────┐      ┌──────────────┐      ┌───────────┐
│  Client  │      │    API GW    │      │ Rate Limiter │      │   Redis   │
└────┬─────┘      └──────┬───────┘      └──────┬───────┘      └─────┬─────┘
     │                   │                     │                    │
     │ 1. GET /api/data  │                     │                    │
     │──────────────────►│                     │                    │
     │                   │                     │                    │
     │                   │ 2. Check limit      │                    │
     │                   │────────────────────►│                    │
     │                   │                     │                    │
     │                   │                     │ 3. Execute Lua     │
     │                   │                     │───────────────────►│
     │                   │                     │                    │
     │                   │                     │ 4. {allowed: true, │
     │                   │                     │    remaining: 42}  │
     │                   │                     │◄───────────────────│
     │                   │                     │                    │
     │                   │ 5. 200 OK           │                    │
     │                   │◄────────────────────│                    │
     │                   │                     │                    │
     │ 6. Response +     │                     │                    │
     │    X-RateLimit-*  │                     │                    │
     │◄──────────────────│                     │                    │
     │                   │                     │                    │
```

### 7.2 Rate Limit Exceeded Flow

```
┌──────────┐      ┌──────────────┐      ┌──────────────┐      ┌───────────┐
│  Client  │      │    API GW    │      │ Rate Limiter │      │   Redis   │
└────┬─────┘      └──────┬───────┘      └──────┬───────┘      └─────┬─────┘
     │                   │                     │                    │
     │ 1. GET /api/data  │                     │                    │
     │──────────────────►│                     │                    │
     │                   │                     │                    │
     │                   │ 2. Check limit      │                    │
     │                   │────────────────────►│                    │
     │                   │                     │                    │
     │                   │                     │ 3. Execute Lua     │
     │                   │                     │───────────────────►│
     │                   │                     │                    │
     │                   │                     │ 4. {allowed: false,│
     │                   │                     │    remaining: 0,   │
     │                   │                     │    reset: 1234...} │
     │                   │                     │◄───────────────────│
     │                   │                     │                    │
     │                   │                     │ 5. Check burst     │
     │                   │                     │    cache (local)   │
     │                   │                     │    → exhausted     │
     │                   │                     │                    │
     │                   │ 6. 429 Too Many     │                    │
     │                   │◄────────────────────│                    │
     │                   │                     │                    │
     │ 7. 429 +          │                     │                    │
     │    Retry-After    │                     │                    │
     │◄──────────────────│                     │                    │
```

---

## 8. Deployment Architecture

### 8.1 Kubernetes Deployment

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                            KUBERNETES CLUSTER                                │
│                                                                              │
│  ┌───────────────────────────────────────────────────────────────────────┐  │
│  │                         NAMESPACE: rate-limiter                        │  │
│  │                                                                        │  │
│  │  ┌─────────────────────────────────────────────────────────────────┐  │  │
│  │  │                    DEPLOYMENT: rate-limiter                      │  │  │
│  │  │                    replicas: 3 (HPA: 3-10)                       │  │  │
│  │  │                                                                  │  │  │
│  │  │  ┌──────────┐    ┌──────────┐    ┌──────────┐                   │  │  │
│  │  │  │  Pod 1   │    │  Pod 2   │    │  Pod 3   │                   │  │  │
│  │  │  │          │    │          │    │          │                   │  │  │
│  │  │  │ CPU: 500m│    │ CPU: 500m│    │ CPU: 500m│                   │  │  │
│  │  │  │ Mem: 512M│    │ Mem: 512M│    │ Mem: 512M│                   │  │  │
│  │  │  └──────────┘    └──────────┘    └──────────┘                   │  │  │
│  │  └─────────────────────────────────────────────────────────────────┘  │  │
│  │                                                                        │  │
│  │  ┌─────────────────────────────────────────────────────────────────┐  │  │
│  │  │                    SERVICE: rate-limiter-svc                     │  │  │
│  │  │                    Type: ClusterIP                               │  │  │
│  │  │                    Port: 8080                                    │  │  │
│  │  └─────────────────────────────────────────────────────────────────┘  │  │
│  │                                                                        │  │
│  │  ┌─────────────────────────────────────────────────────────────────┐  │  │
│  │  │                    CONFIGMAP: rate-limiter-config               │  │  │
│  │  │                    - default-limit: 100                          │  │  │
│  │  │                    - window-seconds: 60                          │  │  │
│  │  │                    - burst-limit: 20                             │  │  │
│  │  └─────────────────────────────────────────────────────────────────┘  │  │
│  └───────────────────────────────────────────────────────────────────────┘  │
│                                                                              │
│  ┌───────────────────────────────────────────────────────────────────────┐  │
│  │                         NAMESPACE: redis                               │  │
│  │                                                                        │  │
│  │  ┌─────────────────────────────────────────────────────────────────┐  │  │
│  │  │              STATEFULSET: redis-cluster (6 pods)                 │  │  │
│  │  │              3 masters + 3 replicas                              │  │  │
│  │  └─────────────────────────────────────────────────────────────────┘  │  │
│  └───────────────────────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## 9. Failure Handling

### 9.1 Failure Scenarios

| Scenario | Impact | Mitigation |
|----------|--------|------------|
| **Redis Master Down** | Writes fail temporarily | Sentinel auto-failover (<30s) |
| **Network Partition** | Split-brain possible | Fail-open with local burst cache |
| **Rate Limiter Pod Crash** | Traffic redistributed | K8s auto-restart + HPA |
| **Redis Overload** | Increased latency | Connection pooling, circuit breaker |
| **DDoS Attack** | Resource exhaustion | Edge rate limiting (Cloudflare) |

### 9.2 Fail-Open vs Fail-Close

```
┌─────────────────────────────────────────────────────────────────┐
│                    FAILURE HANDLING STRATEGY                     │
└─────────────────────────────────────────────────────────────────┘

FAIL-OPEN (Default for most services):
┌─────────────────┐                              
│  Redis Error    │ ──► Allow request ──► Slightly exceed limits
└─────────────────┘     (temporarily)     (acceptable trade-off)

FAIL-CLOSE (For sensitive endpoints):
┌─────────────────┐                              
│  Redis Error    │ ──► Deny request ──► No unauthorized access
└─────────────────┘     (503 response)   (security-critical)

HYBRID (This implementation):
┌─────────────────┐     ┌─────────────────┐
│  Redis Error    │ ──► │ Local Burst     │ ──► Allow limited burst
└─────────────────┘     │ Cache (20 req)  │     then fail-open
                        └─────────────────┘
```

---

## 10. API Design

### 10.1 Rate Limit Check API

```http
POST /rate-limit/check
Content-Type: application/json

{
  "key": "user:12345",           # Required: unique identifier
  "limit": 100,                  # Optional: override default limit
  "windowSeconds": 60,           # Optional: override default window
  "tokensToConsume": 1           # Optional: tokens for this request
}
```

### 10.2 Response Headers

```http
HTTP/1.1 200 OK
X-RateLimit-Limit: 100           # Max requests in window
X-RateLimit-Remaining: 42        # Requests left
X-RateLimit-Reset: 1710672000    # Unix timestamp when reset
Retry-After: 30                  # (Only on 429) Seconds to wait
```

---

## 11. Security Considerations

| Concern | Mitigation |
|---------|------------|
| **Key Enumeration** | Hash/encrypt rate limit keys |
| **Rate Limit Bypass** | Validate keys server-side, not client-provided |
| **Redis Exposure** | VPC-only access, AUTH required |
| **DDoS on Rate Limiter** | Edge protection (Cloudflare/AWS Shield) |
| **Timing Attacks** | Constant-time comparisons |

---

## 12. Future Enhancements

1. **Machine Learning**: Adaptive rate limits based on traffic patterns
2. **Geographic Rate Limits**: Different limits per region
3. **Request Priority Queuing**: Queue low-priority requests instead of reject
4. **Cost-Based Limits**: Different weights for expensive operations
5. **Real-Time Dashboard**: Live visualization of rate limit status

---

## 13. References

- [Stripe Rate Limiting](https://stripe.com/blog/rate-limiters)
- [Google Cloud Rate Limiting](https://cloud.google.com/architecture/rate-limiting-strategies-techniques)
- [Redis Rate Limiting Patterns](https://redis.io/commands/incr#pattern-rate-limiter)
- [Token Bucket Wikipedia](https://en.wikipedia.org/wiki/Token_bucket)
