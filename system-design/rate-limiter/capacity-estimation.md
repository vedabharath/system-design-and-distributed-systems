# Rate Limiter - Capacity Estimation

## 1. Traffic Estimation

### 1.1 Assumptions

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              BASELINE ASSUMPTIONS                                │
└─────────────────────────────────────────────────────────────────────────────────┘

Service Profile:
├── Type: API Platform (similar to Stripe, Twilio, SendGrid)
├── Users: 10 million registered users
├── DAU: 1 million daily active users (10% of total)
├── API Calls/User/Day: 100 average
└── Peak Multiplier: 3x (during peak hours)

Rate Limit Rules:
├── Default: 100 requests/minute per user
├── Tiers: Free (60/min), Pro (600/min), Enterprise (6000/min)
└── Unique Keys: ~5 million active rate limit keys
```

### 1.2 Traffic Calculations

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           DAILY TRAFFIC ESTIMATION                               │
└─────────────────────────────────────────────────────────────────────────────────┘

Daily API Calls:
    = DAU × Calls/User/Day
    = 1,000,000 × 100
    = 100,000,000 calls/day
    = 100 million calls/day

Requests Per Second (Average):
    = Daily Calls / 86400 seconds
    = 100,000,000 / 86,400
    = 1,157 requests/second (average)

Requests Per Second (Peak):
    = Average RPS × Peak Multiplier
    = 1,157 × 3
    = ~3,500 requests/second (peak)

Rate Limit Checks Per Second:
    = RPS × Checks/Request (typically 1-2)
    = 3,500 × 1.5
    = ~5,250 rate limit checks/second (peak)
```

### 1.3 Traffic Summary

| Metric | Value | Notes |
|--------|-------|-------|
| **Daily Requests** | 100M | API calls to be rate limited |
| **Average RPS** | 1,157 | Requests per second |
| **Peak RPS** | 3,500 | 3x peak multiplier |
| **Rate Limit Checks/sec** | 5,250 | Peak rate limit operations |
| **Unique Keys** | 5M | Active rate limit buckets |

---

## 2. Storage Estimation

### 2.1 Redis Memory Calculation

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           REDIS STORAGE PER KEY                                  │
└─────────────────────────────────────────────────────────────────────────────────┘

Key Structure:
    Key:    "rate_limit:user_12345678"        ~30 bytes
    Type:   HASH

Hash Fields:
    ├── tokens:         "42.5"                ~10 bytes
    └── last_refill_ms: "1710672000000"       ~15 bytes

Memory Breakdown (per key):
┌────────────────────────┬─────────────┐
│ Component              │ Bytes       │
├────────────────────────┼─────────────┤
│ Key overhead           │ ~40 bytes   │
│ Key string             │ ~30 bytes   │
│ Hash overhead          │ ~20 bytes   │
│ Field: tokens          │ ~15 bytes   │
│ Field: last_refill_ms  │ ~20 bytes   │
│ TTL metadata           │ ~8 bytes    │
├────────────────────────┼─────────────┤
│ TOTAL per key          │ ~133 bytes  │
└────────────────────────┴─────────────┘

Let's round to: ~150 bytes per key (with fragmentation)
```

### 2.2 Total Redis Memory

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           TOTAL MEMORY CALCULATION                               │
└─────────────────────────────────────────────────────────────────────────────────┘

Active Keys = 5,000,000 (concurrent rate limit buckets)

Total Memory:
    = Keys × Memory/Key
    = 5,000,000 × 150 bytes
    = 750,000,000 bytes
    = 750 MB

With 2x safety margin:
    = 750 MB × 2
    = 1.5 GB

Recommended Redis Memory:
    = 2 GB minimum
    = 4 GB for comfortable headroom

┌────────────────────────┬─────────────┬─────────────┐
│ Active Keys            │ Raw Memory  │ Recommended │
├────────────────────────┼─────────────┼─────────────┤
│ 1 million              │ 150 MB      │ 512 MB      │
│ 5 million              │ 750 MB      │ 2 GB        │
│ 10 million             │ 1.5 GB      │ 4 GB        │
│ 50 million             │ 7.5 GB      │ 16 GB       │
│ 100 million            │ 15 GB       │ 32 GB       │
└────────────────────────┴─────────────┴─────────────┘
```

### 2.3 Local Burst Cache Memory

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                        LOCAL BURST CACHE (CAFFEINE)                              │
└─────────────────────────────────────────────────────────────────────────────────┘

Cache Entry:
    Key:   String (user ID)              ~40 bytes
    Value: AtomicInteger                 ~16 bytes
    Overhead: Caffeine node              ~50 bytes
    ─────────────────────────────────────────────
    Total per entry:                     ~106 bytes

Max Entries: 100,000 (configured limit)

Memory per instance:
    = 100,000 × 106 bytes
    = 10.6 MB

With 3 instances:
    = 10.6 MB × 3
    = ~32 MB total across cluster

Note: Burst cache is per-instance, not shared
```

---

## 3. Bandwidth Estimation

### 3.1 Request/Response Sizes

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           MESSAGE SIZE ESTIMATION                                │
└─────────────────────────────────────────────────────────────────────────────────┘

Rate Limit Check Request:
┌─────────────────────────────────────────────────────────────────┐
│ POST /rate-limit/check                                          │
│ Content-Type: application/json                                  │
│                                                                 │
│ {                                                               │
│   "key": "user_12345678",                                      │
│   "limit": 100,                                                │
│   "windowSeconds": 60,                                         │
│   "tokensToConsume": 1                                         │
│ }                                                               │
└─────────────────────────────────────────────────────────────────┘
Request size: ~200 bytes (with headers)

Rate Limit Check Response:
┌─────────────────────────────────────────────────────────────────┐
│ HTTP/1.1 200 OK                                                 │
│ X-RateLimit-Limit: 100                                         │
│ X-RateLimit-Remaining: 42                                      │
│ X-RateLimit-Reset: 1710672000000                               │
│                                                                 │
│ {                                                               │
│   "allowed": true,                                             │
│   "remainingTokens": 42,                                       │
│   "resetTime": 1710672000000,                                  │
│   "limit": 100,                                                │
│   "windowSeconds": 60                                          │
│ }                                                               │
└─────────────────────────────────────────────────────────────────┘
Response size: ~250 bytes (with headers)

Total per request: ~450 bytes
```

### 3.2 Bandwidth Calculation

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           BANDWIDTH REQUIREMENTS                                 │
└─────────────────────────────────────────────────────────────────────────────────┘

Peak Traffic:
    = 5,250 requests/second × 450 bytes
    = 2,362,500 bytes/second
    = 2.36 MB/second
    = 18.9 Mbps

Daily Bandwidth:
    = Average RPS × 450 bytes × 86400 seconds
    = 1,157 × 450 × 86,400
    = 45 GB/day

Monthly Bandwidth:
    = 45 GB × 30
    = 1.35 TB/month

┌────────────────────────┬─────────────┐
│ Metric                 │ Value       │
├────────────────────────┼─────────────┤
│ Peak Bandwidth         │ 19 Mbps     │
│ Average Bandwidth      │ 6 Mbps      │
│ Daily Transfer         │ 45 GB       │
│ Monthly Transfer       │ 1.35 TB     │
└────────────────────────┴─────────────┘
```

### 3.3 Redis Network Traffic

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           REDIS NETWORK TRAFFIC                                  │
└─────────────────────────────────────────────────────────────────────────────────┘

Lua Script Call (EVALSHA):
    Request:  ~150 bytes (key + args)
    Response: ~50 bytes (result array)
    Total:    ~200 bytes per operation

Redis Traffic:
    = 5,250 ops/sec × 200 bytes
    = 1,050,000 bytes/second
    = 1.05 MB/second
    = 8.4 Mbps

Redis Daily Transfer:
    = 1.05 MB/sec × 86,400 seconds
    = 90.7 GB/day
```

---

## 4. Compute Estimation

### 4.1 Rate Limiter Service

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                        RATE LIMITER SERVICE SIZING                               │
└─────────────────────────────────────────────────────────────────────────────────┘

Performance Characteristics:
├── Latency Target: P99 < 10ms
├── Throughput per instance: ~5,000 req/sec
├── CPU: Mostly I/O bound (Redis calls)
└── Memory: JVM heap + burst cache

Single Instance Capacity:
    = 5,000 requests/second
    = 300,000 requests/minute
    = 18,000,000 requests/hour

Instances Needed (Peak):
    = Peak RPS / Capacity per instance
    = 5,250 / 5,000
    = 1.05 instances

With redundancy and headroom:
    = 3 instances minimum
    = Scale up to 10 with HPA

Resource per Instance:
┌────────────────────────┬─────────────┐
│ Resource               │ Value       │
├────────────────────────┼─────────────┤
│ CPU Request            │ 500m        │
│ CPU Limit              │ 1000m       │
│ Memory Request         │ 512Mi       │
│ Memory Limit           │ 1Gi         │
│ JVM Heap               │ 384Mi       │
└────────────────────────┴─────────────┘
```

### 4.2 Redis Cluster Sizing

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           REDIS CLUSTER SIZING                                   │
└─────────────────────────────────────────────────────────────────────────────────┘

Redis Performance (per node):
├── Operations/sec: 100,000+ (for simple commands)
├── Lua Script ops/sec: ~50,000 (more complex)
└── Latency: sub-millisecond (P99 < 1ms)

Our Requirements:
├── Peak ops/sec: 5,250
├── Memory: 2 GB (active keys)
└── Availability: 99.99%

Cluster Configuration:
┌────────────────────────────────────────────────────────────────────────────────┐
│                      RECOMMENDED: 3 Masters + 3 Replicas                        │
│                                                                                 │
│   Master 1 (Shard 1)     Master 2 (Shard 2)     Master 3 (Shard 3)            │
│   ├── Memory: 2GB        ├── Memory: 2GB        ├── Memory: 2GB               │
│   ├── CPU: 1 core        ├── CPU: 1 core        ├── CPU: 1 core               │
│   └── Replica 1          └── Replica 2          └── Replica 3                 │
│                                                                                 │
│   Total Memory: 6GB × 2 (master+replica) = 12GB                                │
│   Total Ops Capacity: 150,000 ops/sec                                          │
└────────────────────────────────────────────────────────────────────────────────┘

Node Specifications:
┌────────────────────────┬─────────────┐
│ Resource               │ Value       │
├────────────────────────┼─────────────┤
│ Instance Type          │ r6g.medium  │
│ vCPU                   │ 1           │
│ Memory                 │ 8 GB        │
│ Network                │ Up to 10 Gbps│
│ Nodes                  │ 6           │
└────────────────────────┴─────────────┘
```

---

## 5. Latency Analysis

### 5.1 Latency Breakdown

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           LATENCY BREAKDOWN (P99)                                │
└─────────────────────────────────────────────────────────────────────────────────┘

Component                              P50        P95        P99
─────────────────────────────────────────────────────────────────
Network: Client → Rate Limiter         0.5ms      1ms        2ms
JSON Parsing (request)                 0.1ms      0.2ms      0.5ms
Rate Limit Logic                       0.05ms     0.1ms      0.2ms
Network: Rate Limiter → Redis          0.2ms      0.5ms      1ms
Redis Lua Script Execution             0.1ms      0.3ms      0.5ms
Network: Redis → Rate Limiter          0.2ms      0.5ms      1ms
JSON Serialization (response)          0.1ms      0.2ms      0.5ms
Network: Rate Limiter → Client         0.5ms      1ms        2ms
─────────────────────────────────────────────────────────────────
TOTAL                                  1.75ms     3.8ms      7.7ms

Target: P99 < 10ms ✓
```

### 5.2 Latency Optimization

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                        LATENCY OPTIMIZATION STRATEGIES                           │
└─────────────────────────────────────────────────────────────────────────────────┘

1. CONNECTION POOLING
   ├── Pre-establish Redis connections
   ├── Avoid connection overhead per request
   └── Config: max-active=50, min-idle=5

2. LUA SCRIPT CACHING
   ├── Load script once: SCRIPT LOAD
   ├── Execute with EVALSHA (not EVAL)
   └── Saves: ~0.5ms per request

3. LOCAL BURST CACHE
   ├── Serve burst requests from memory
   ├── No Redis round-trip for bursts
   └── Saves: ~2ms for burst requests

4. SAME-AZ DEPLOYMENT
   ├── Deploy rate limiter and Redis in same AZ
   ├── Network latency: <0.5ms vs 2-5ms cross-AZ
   └── Saves: ~3ms per request
```

---

## 6. Availability & Redundancy

### 6.1 SLA Calculation

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           AVAILABILITY CALCULATION                               │
└─────────────────────────────────────────────────────────────────────────────────┘

Target SLA: 99.99% (4 nines)
Allowed Downtime: 52.6 minutes/year

Component Availability:
├── Rate Limiter (3 replicas): 99.99%
├── Redis Cluster (3 masters): 99.99%
├── Load Balancer (managed): 99.999%
└── Network (cloud): 99.99%

Combined Availability:
    = 0.9999 × 0.9999 × 0.99999 × 0.9999
    = 0.9997
    = 99.97%

To achieve 99.99%:
├── Add health checks (auto-recovery)
├── Multi-AZ deployment
├── Automated failover
└── Circuit breaker for Redis failures
```

### 6.2 Failure Scenarios

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           FAILURE SCENARIO ANALYSIS                              │
└─────────────────────────────────────────────────────────────────────────────────┘

Scenario 1: Single Rate Limiter Pod Crash
├── Impact: Traffic redistributed to remaining pods
├── Recovery: K8s restarts pod in ~30 seconds
├── Mitigation: 3+ replicas, graceful shutdown
└── User Impact: None (handled by LB)

Scenario 2: Redis Master Failure
├── Impact: Shard unavailable for writes (5-30 seconds)
├── Recovery: Sentinel promotes replica to master
├── Mitigation: Local burst cache absorbs requests
└── User Impact: Minimal (burst cache fallback)

Scenario 3: Network Partition
├── Impact: Split-brain risk
├── Recovery: Manual intervention may be needed
├── Mitigation: Fail-open strategy
└── User Impact: May temporarily exceed rate limits

Scenario 4: Full Redis Cluster Down
├── Impact: All rate limiting fails
├── Recovery: Depends on failure cause
├── Mitigation: Fail-open (allow all traffic)
└── User Impact: No rate limiting (acceptable trade-off)
```

---

## 7. Scaling Projections

### 7.1 Growth Scenarios

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           SCALING PROJECTIONS                                    │
└─────────────────────────────────────────────────────────────────────────────────┘

                    CURRENT      6 MONTHS      1 YEAR       2 YEARS
─────────────────────────────────────────────────────────────────────────────────
Users              10M          15M           25M          50M
DAU                1M           1.5M          2.5M         5M
Daily Requests     100M         150M          250M         500M
Peak RPS           3.5K         5.25K         8.75K        17.5K
Active Keys        5M           7.5M          12.5M        25M
─────────────────────────────────────────────────────────────────────────────────
Redis Memory       2GB          3GB           5GB          10GB
Redis Nodes        6            6             6            12
Rate Limiter Pods  3            3             5            10
─────────────────────────────────────────────────────────────────────────────────
```

### 7.2 Scaling Triggers

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           HPA SCALING TRIGGERS                                   │
└─────────────────────────────────────────────────────────────────────────────────┘

Rate Limiter Service:
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: rate-limiter-hpa
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: rate-limiter
  minReplicas: 3
  maxReplicas: 10
  metrics:
  - type: Resource
    resource:
      name: cpu
      target:
        type: Utilization
        averageUtilization: 70
  - type: Pods
    pods:
      metric:
        name: rate_limiter_requests_per_second
      target:
        type: AverageValue
        averageValue: 4000

Redis Cluster Scaling Triggers:
├── Memory utilization > 70%: Add shards
├── Operations/sec > 40K/node: Add replicas for reads
└── Latency P99 > 5ms: Investigate, possibly scale
```

---

## 8. Cost Estimation

### 8.1 AWS Cost Breakdown

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           MONTHLY COST ESTIMATION (AWS)                          │
└─────────────────────────────────────────────────────────────────────────────────┘

Rate Limiter Service (EKS):
┌────────────────────────────────────────────────────────────────────────────────┐
│ Component              │ Specs              │ Count │ $/hr    │ $/month       │
├────────────────────────┼────────────────────┼───────┼─────────┼───────────────┤
│ EKS Cluster            │ Control plane      │ 1     │ $0.10   │ $73           │
│ EC2 (c6g.large)        │ 2 vCPU, 4GB        │ 3     │ $0.068  │ $147          │
│ Load Balancer (ALB)    │ Application LB     │ 1     │ $0.023  │ $17 + $8/LCU  │
├────────────────────────┼────────────────────┼───────┼─────────┼───────────────┤
│ SUBTOTAL               │                    │       │         │ ~$245         │
└────────────────────────┴────────────────────┴───────┴─────────┴───────────────┘

Redis Cluster (ElastiCache):
┌────────────────────────────────────────────────────────────────────────────────┐
│ Component              │ Specs              │ Count │ $/hr    │ $/month       │
├────────────────────────┼────────────────────┼───────┼─────────┼───────────────┤
│ cache.r6g.large        │ 2 vCPU, 13GB       │ 6     │ $0.179  │ $773          │
│ Backup storage         │ 10 GB              │ 1     │         │ $1            │
├────────────────────────┼────────────────────┼───────┼─────────┼───────────────┤
│ SUBTOTAL               │                    │       │         │ ~$774         │
└────────────────────────┴────────────────────┴───────┴─────────┴───────────────┘

Data Transfer:
┌────────────────────────────────────────────────────────────────────────────────┐
│ Type                   │ Volume             │ Rate      │ $/month             │
├────────────────────────┼────────────────────┼───────────┼─────────────────────┤
│ Internet egress        │ 1.35 TB            │ $0.09/GB  │ $122                │
│ Inter-AZ               │ 500 GB             │ $0.01/GB  │ $5                  │
├────────────────────────┼────────────────────┼───────────┼─────────────────────┤
│ SUBTOTAL               │                    │           │ ~$127               │
└────────────────────────┴────────────────────┴───────────┴─────────────────────┘

Monitoring:
┌────────────────────────────────────────────────────────────────────────────────┐
│ Service                │ Specs              │ $/month                         │
├────────────────────────┼────────────────────┼─────────────────────────────────┤
│ CloudWatch Logs        │ 50 GB ingestion    │ $25                             │
│ CloudWatch Metrics     │ Custom metrics     │ $15                             │
│ X-Ray                  │ Traces             │ $10                             │
├────────────────────────┼────────────────────┼─────────────────────────────────┤
│ SUBTOTAL               │                    │ ~$50                            │
└────────────────────────┴────────────────────┴─────────────────────────────────┘

═══════════════════════════════════════════════════════════════════════════════
TOTAL MONTHLY COST: ~$1,196/month
═══════════════════════════════════════════════════════════════════════════════

Cost per million rate limit checks:
    = $1,196 / (100M × 30 days)
    = $1,196 / 3,000M
    = $0.0004 per 1000 checks
    = $0.40 per million checks
```

### 8.2 Cost Optimization

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           COST OPTIMIZATION OPTIONS                              │
└─────────────────────────────────────────────────────────────────────────────────┘

1. RESERVED INSTANCES (1-year)
   ├── EC2: 30% savings → $103/month savings
   ├── ElastiCache: 30% savings → $232/month savings
   └── Total savings: ~$335/month

2. GRAVITON INSTANCES
   ├── Already using c6g/r6g (ARM)
   └── 20% better price/performance than x86

3. RIGHT-SIZING
   ├── Start with smaller instances
   ├── Scale based on actual usage
   └── Potential savings: 20-30%

4. SPOT INSTANCES (for non-critical environments)
   ├── Dev/staging: 70% savings
   └── Not recommended for production

Optimized Monthly Cost: ~$850/month (with reserved instances)
```

---

## 9. Capacity Summary

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           CAPACITY SUMMARY                                       │
└─────────────────────────────────────────────────────────────────────────────────┘

TRAFFIC
├── Daily Requests:        100 million
├── Peak RPS:              3,500
└── Rate Limit Checks/sec: 5,250

STORAGE
├── Redis Memory:          2 GB (5M keys)
├── Burst Cache/instance:  11 MB
└── Total Storage:         2.1 GB

COMPUTE
├── Rate Limiter Pods:     3 (min) to 10 (max)
├── Redis Nodes:           6 (3 masters + 3 replicas)
└── Total vCPUs:           12

NETWORK
├── Peak Bandwidth:        19 Mbps
├── Daily Transfer:        45 GB
└── Monthly Transfer:      1.35 TB

LATENCY
├── P50:                   1.75 ms
├── P95:                   3.8 ms
└── P99:                   7.7 ms (target: <10ms ✓)

AVAILABILITY
├── Target SLA:            99.99%
├── Calculated:            99.97%
└── Allowed Downtime:      ~53 minutes/year

COST
├── Monthly (on-demand):   $1,196
├── Monthly (reserved):    $850
└── Cost per million:      $0.40
```

---

## 10. References

- HLD: `system-design/rate-limiter/HLD.md`
- LLD: `system-design/rate-limiter/LLD.md`
- Implementation: `implementations/rate-limiter-service/`
- AWS Pricing: https://aws.amazon.com/pricing/
- Redis Performance: https://redis.io/docs/management/optimization/benchmarks/
