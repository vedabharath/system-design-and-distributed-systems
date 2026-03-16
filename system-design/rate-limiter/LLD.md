# Rate Limiter - Low Level Design (LLD)

## 1. Class Diagram

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              CLASS DIAGRAM                                       │
└─────────────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────┐
│   RateLimiterController     │
├─────────────────────────────┤
│ - rateLimiterService        │
├─────────────────────────────┤
│ + checkRateLimit()          │
│ + getRateLimitStatus()      │
│ + resetRateLimit()          │
│ + healthCheck()             │
└──────────────┬──────────────┘
               │ uses
               ▼
┌─────────────────────────────┐
│    RateLimiterService       │
├─────────────────────────────┤
│ - redisRepository           │
│ - burstCache                │
│ - config                    │
│ - metrics (Timer, Counter)  │
├─────────────────────────────┤
│ + checkRateLimit()          │
│ + resetRateLimit()          │
│ + getRateLimitStatus()      │
│ - doCheckRateLimit()        │
└──────────────┬──────────────┘
               │
       ┌───────┴───────┐
       │               │
       ▼               ▼
┌─────────────────┐  ┌─────────────────────┐
│ LocalBurstCache │  │RedisRateLimiterRepo │
├─────────────────┤  ├─────────────────────┤
│ - cache         │  │ - redisTemplate     │
│ - config        │  │ - luaScript         │
│ - metrics       │  │ - config            │
├─────────────────┤  │ - metrics           │
│ + tryConsume()  │  ├─────────────────────┤
│ + getRemaining()│  │ + checkRateLimit()  │
│ + reset()       │  │ + resetRateLimit()  │
│ + clearAll()    │  │ + getCurrentTokens()│
│ + getStats()    │  └──────────┬──────────┘
└─────────────────┘              │ uses
                                 ▼
                    ┌─────────────────────┐
                    │ TokenBucketAlgorithm│
                    ├─────────────────────┤
                    │ (stateless)         │
                    ├─────────────────────┤
                    │ + tryConsume()      │
                    │ + createNewBucket() │
                    │ - calculateReset()  │
                    └─────────────────────┘

┌─────────────────────────────────────────────────────────────────────────────────┐
│                              DATA MODELS                                         │
└─────────────────────────────────────────────────────────────────────────────────┘

┌─────────────────────┐    ┌─────────────────────┐    ┌─────────────────────┐
│  RateLimitRequest   │    │  RateLimitResponse  │    │    TokenBucket      │
├─────────────────────┤    ├─────────────────────┤    ├─────────────────────┤
│ - key: String       │    │ - allowed: boolean  │    │ - tokens: double    │
│ - limit: Integer    │    │ - remainingTokens   │    │ - lastRefillMs: long│
│ - windowSeconds     │    │ - resetTime: long   │    │ - maxTokens: int    │
│ - tokensToConsume   │    │ - limit: int        │    ├─────────────────────┤
├─────────────────────┤    │ - windowSeconds     │    │ + createFull()      │
│ + builder()         │    │ - error: String     │    └─────────────────────┘
└─────────────────────┘    ├─────────────────────┤
                           │ + allowed()         │
                           │ + denied()          │
                           │ + error()           │
                           └─────────────────────┘

┌─────────────────────┐
│   RateLimitConfig   │
├─────────────────────┤
│ - defaultLimit      │
│ - windowSeconds     │
│ - burstLimit        │
│ - keyPrefix         │
│ - burstCacheEnabled │
│ - burstCacheTtl     │
├─────────────────────┤
│ + getRefillRate()   │
│ + getMaxCapacity()  │
└─────────────────────┘
```

---

## 2. Sequence Diagrams

### 2.1 Successful Rate Limit Check

```
┌────────┐     ┌────────────────┐     ┌───────────────┐     ┌─────────────┐     ┌───────┐
│ Client │     │   Controller   │     │    Service    │     │  RedisRepo  │     │ Redis │
└───┬────┘     └───────┬────────┘     └───────┬───────┘     └──────┬──────┘     └───┬───┘
    │                  │                      │                    │                │
    │ POST /check      │                      │                    │                │
    │ {key:"user123"}  │                      │                    │                │
    │─────────────────►│                      │                    │                │
    │                  │                      │                    │                │
    │                  │ checkRateLimit(req)  │                    │                │
    │                  │─────────────────────►│                    │                │
    │                  │                      │                    │                │
    │                  │                      │ checkRateLimit()   │                │
    │                  │                      │───────────────────►│                │
    │                  │                      │                    │                │
    │                  │                      │                    │ EVALSHA        │
    │                  │                      │                    │ token_bucket   │
    │                  │                      │                    │ {key, 100, 60} │
    │                  │                      │                    │───────────────►│
    │                  │                      │                    │                │
    │                  │                      │                    │ [1, 99, reset] │
    │                  │                      │                    │◄───────────────│
    │                  │                      │                    │                │
    │                  │                      │ TokenBucketResult  │                │
    │                  │                      │ {allowed:true,     │                │
    │                  │                      │  remaining:99}     │                │
    │                  │                      │◄───────────────────│                │
    │                  │                      │                    │                │
    │                  │ RateLimitResponse    │                    │                │
    │                  │ {allowed:true,       │                    │                │
    │                  │  remaining:99}       │                    │                │
    │                  │◄─────────────────────│                    │                │
    │                  │                      │                    │                │
    │ 200 OK           │                      │                    │                │
    │ X-RateLimit-*    │                      │                    │                │
    │◄─────────────────│                      │                    │                │
    │                  │                      │                    │                │
```

### 2.2 Rate Limit Exceeded with Burst Fallback

```
┌────────┐     ┌────────────────┐     ┌───────────────┐     ┌─────────────┐     ┌────────────┐
│ Client │     │   Controller   │     │    Service    │     │  RedisRepo  │     │ BurstCache │
└───┬────┘     └───────┬────────┘     └───────┬───────┘     └──────┬──────┘     └─────┬──────┘
    │                  │                      │                    │                  │
    │ POST /check      │                      │                    │                  │
    │ {key:"user123"}  │                      │                    │                  │
    │─────────────────►│                      │                    │                  │
    │                  │                      │                    │                  │
    │                  │ checkRateLimit(req)  │                    │                  │
    │                  │─────────────────────►│                    │                  │
    │                  │                      │                    │                  │
    │                  │                      │ checkRateLimit()   │                  │
    │                  │                      │───────────────────►│                  │
    │                  │                      │                    │                  │
    │                  │                      │ {allowed:false,    │                  │
    │                  │                      │  remaining:0}      │                  │
    │                  │                      │◄───────────────────│                  │
    │                  │                      │                    │                  │
    │                  │                      │ tryConsumeBurstToken("user123")       │
    │                  │                      │─────────────────────────────────────►│
    │                  │                      │                    │                  │
    │                  │                      │                    │  burstTokens--   │
    │                  │                      │                    │  return true     │
    │                  │                      │◄─────────────────────────────────────│
    │                  │                      │                    │                  │
    │                  │ RateLimitResponse    │                    │                  │
    │                  │ {allowed:true,       │  (from burst)      │                  │
    │                  │  remaining:0}        │                    │                  │
    │                  │◄─────────────────────│                    │                  │
    │                  │                      │                    │                  │
    │ 200 OK           │                      │                    │                  │
    │◄─────────────────│                      │                    │                  │
```

### 2.3 Complete Denial (Redis + Burst Exhausted)

```
┌────────┐     ┌────────────────┐     ┌───────────────┐     ┌─────────────┐     ┌────────────┐
│ Client │     │   Controller   │     │    Service    │     │  RedisRepo  │     │ BurstCache │
└───┬────┘     └───────┬────────┘     └───────┬───────┘     └──────┬──────┘     └─────┬──────┘
    │                  │                      │                    │                  │
    │ POST /check      │                      │                    │                  │
    │─────────────────►│                      │                    │                  │
    │                  │                      │                    │                  │
    │                  │ checkRateLimit(req)  │                    │                  │
    │                  │─────────────────────►│                    │                  │
    │                  │                      │                    │                  │
    │                  │                      │ checkRateLimit()   │                  │
    │                  │                      │───────────────────►│                  │
    │                  │                      │                    │                  │
    │                  │                      │ {allowed:false}    │                  │
    │                  │                      │◄───────────────────│                  │
    │                  │                      │                    │                  │
    │                  │                      │ tryConsumeBurstToken()                │
    │                  │                      │─────────────────────────────────────►│
    │                  │                      │                    │                  │
    │                  │                      │         false (exhausted)             │
    │                  │                      │◄─────────────────────────────────────│
    │                  │                      │                    │                  │
    │                  │ RateLimitResponse    │                    │                  │
    │                  │ {allowed:false,      │                    │                  │
    │                  │  resetTime:...}      │                    │                  │
    │                  │◄─────────────────────│                    │                  │
    │                  │                      │                    │                  │
    │ 429 Too Many     │                      │                    │                  │
    │ Retry-After: 30  │                      │                    │                  │
    │◄─────────────────│                      │                    │                  │
```

---

## 3. Token Bucket Algorithm - Detailed Implementation

### 3.1 Algorithm Pseudocode

```
FUNCTION tryConsume(bucket, tokensToConsume, maxTokens, windowSeconds, currentTime):
    
    # Step 1: Calculate elapsed time since last refill
    elapsedMs = currentTime - bucket.lastRefillTimestamp
    elapsedSeconds = elapsedMs / 1000.0
    
    # Step 2: Calculate refill rate
    refillRate = maxTokens / windowSeconds    # tokens per second
    
    # Step 3: Calculate tokens to add
    tokensToAdd = elapsedSeconds × refillRate
    
    # Step 4: Refill bucket (cap at max)
    newTokens = MIN(bucket.tokens + tokensToAdd, maxTokens)
    
    # Step 5: Check if enough tokens available
    IF newTokens >= tokensToConsume:
        allowed = TRUE
        newTokens = newTokens - tokensToConsume
    ELSE:
        allowed = FALSE
        # Don't consume tokens on denial
    
    # Step 6: Calculate reset time
    tokensNeeded = maxTokens - newTokens
    secondsUntilFull = tokensNeeded / refillRate
    resetTime = currentTime + (secondsUntilFull × 1000)
    
    # Step 7: Update bucket state
    bucket.tokens = newTokens
    bucket.lastRefillTimestamp = currentTime
    
    RETURN {allowed, newTokens, resetTime}
```

### 3.2 Token Math Examples

```
EXAMPLE 1: First Request (Full Bucket)
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
Config: 100 tokens / 60 seconds

Initial State:
  tokens = 100
  lastRefillMs = 1000000

Request at t=1000000:
  elapsed = 0ms
  tokensToAdd = 0
  newTokens = MIN(100 + 0, 100) = 100
  allowed = TRUE (100 >= 1)
  afterConsume = 100 - 1 = 99

Result: ALLOWED, remaining = 99


EXAMPLE 2: Request After Partial Window
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
Config: 100 tokens / 60 seconds

Previous State:
  tokens = 0 (exhausted)
  lastRefillMs = 1000000

Request at t=1030000 (30 seconds later):
  elapsed = 30000ms = 30s
  refillRate = 100/60 = 1.67 tokens/sec
  tokensToAdd = 30 × 1.67 = 50
  newTokens = MIN(0 + 50, 100) = 50
  allowed = TRUE (50 >= 1)
  afterConsume = 50 - 1 = 49

Result: ALLOWED, remaining = 49


EXAMPLE 3: Burst Request Exceeding Tokens
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
Config: 100 tokens / 60 seconds

Current State:
  tokens = 3
  lastRefillMs = now

Request for 5 tokens:
  newTokens = 3 (no elapsed time)
  allowed = FALSE (3 < 5)
  tokens unchanged = 3

Result: DENIED, remaining = 3, retryAfter = ~1.2 seconds
```

---

## 4. Redis Lua Script - Detailed Breakdown

```lua
--[ [
    RATE_LIMITER.lua
    
    Atomic token bucket implementation in Redis.
    
    ATOMICITY GUARANTEE:
    - Redis is single-threaded
    - Lua scripts execute atomically
    - No other command can interleave
    
    TIME COMPLEXITY: O(1)
    SPACE COMPLEXITY: O(1) per key
]]

-- ═══════════════════════════════════════════════════════════════════
-- INPUT ARGUMENTS
-- ═══════════════════════════════════════════════════════════════════

local key            = KEYS[1]           -- rate_limit:user123
local max_tokens     = tonumber(ARGV[1]) -- 100
local window_seconds = tonumber(ARGV[2]) -- 60
local tokens_consume = tonumber(ARGV[3]) -- 1
local now_ms         = tonumber(ARGV[4]) -- 1710672000000

-- ═══════════════════════════════════════════════════════════════════
-- STEP 1: Calculate refill rate (tokens per millisecond)
-- ═══════════════════════════════════════════════════════════════════

local refill_rate = max_tokens / (window_seconds * 1000)
-- Example: 100 / 60000 = 0.00167 tokens/ms

-- ═══════════════════════════════════════════════════════════════════
-- STEP 2: Get current bucket state from Redis
-- ═══════════════════════════════════════════════════════════════════

local bucket = redis.call('HMGET', key, 'tokens', 'last_refill_ms')
local current_tokens = tonumber(bucket[1])
local last_refill_ms = tonumber(bucket[2])

-- ═══════════════════════════════════════════════════════════════════
-- STEP 3: Initialize new bucket if doesn't exist
-- ═══════════════════════════════════════════════════════════════════

if current_tokens == nil then
    current_tokens = max_tokens  -- Start with full bucket
    last_refill_ms = now_ms
end

-- ═══════════════════════════════════════════════════════════════════
-- STEP 4: Calculate token refill
-- ═══════════════════════════════════════════════════════════════════

local elapsed_ms   = now_ms - last_refill_ms
local tokens_add   = elapsed_ms * refill_rate
current_tokens     = math.min(current_tokens + tokens_add, max_tokens)

-- ═══════════════════════════════════════════════════════════════════
-- STEP 5: Check if request is allowed
-- ═══════════════════════════════════════════════════════════════════

local allowed = 0
if current_tokens >= tokens_consume then
    current_tokens = current_tokens - tokens_consume
    allowed = 1
end

-- ═══════════════════════════════════════════════════════════════════
-- STEP 6: Calculate reset time
-- ═══════════════════════════════════════════════════════════════════

local tokens_needed  = max_tokens - current_tokens
local ms_until_full  = tokens_needed / refill_rate
local reset_time_ms  = now_ms + ms_until_full

-- ═══════════════════════════════════════════════════════════════════
-- STEP 7: Save updated state to Redis
-- ═══════════════════════════════════════════════════════════════════

redis.call('HSET', key, 'tokens', current_tokens, 'last_refill_ms', now_ms)
redis.call('EXPIRE', key, window_seconds * 2)  -- Auto-cleanup stale keys

-- ═══════════════════════════════════════════════════════════════════
-- RETURN: {allowed (0/1), remaining_tokens, reset_time_ms}
-- ═══════════════════════════════════════════════════════════════════

return {allowed, math.floor(current_tokens), reset_time_ms}
```

### 4.1 Redis Data Structure

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              REDIS HASH STRUCTURE                                │
└─────────────────────────────────────────────────────────────────────────────────┘

Key: "rate_limit:user123"

┌──────────────────┬─────────────────────────────────────────────────────────────┐
│     Field        │                        Value                                 │
├──────────────────┼─────────────────────────────────────────────────────────────┤
│ tokens           │ 42.5 (double - allows fractional refill)                    │
│ last_refill_ms   │ 1710672000000 (Unix timestamp in milliseconds)              │
└──────────────────┴─────────────────────────────────────────────────────────────┘

TTL: 120 seconds (2 × 60s window)

Memory per key: ~100 bytes
  - Key overhead: ~40 bytes
  - Hash overhead: ~20 bytes
  - Field names: ~20 bytes
  - Values: ~20 bytes
```

---

## 5. Local Burst Cache Implementation

### 5.1 Caffeine Cache Configuration

```java
Cache<String, AtomicInteger> burstCache = Caffeine.newBuilder()
    .expireAfterWrite(10, TimeUnit.SECONDS)  // TTL for burst reset
    .maximumSize(100_000)                     // Max keys to prevent OOM
    .recordStats()                            // Enable monitoring
    .build();
```

### 5.2 Burst Token Flow

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                          BURST CACHE LOGIC                                       │
└─────────────────────────────────────────────────────────────────────────────────┘

tryConsumeBurstToken("user123"):

    ┌─────────────────────────────────────────────────────────────────────────┐
    │  burstCache.get("user123", k -> new AtomicInteger(20))                  │
    │                                                                          │
    │  IF key exists:                                                         │
    │      return existing AtomicInteger                                      │
    │  ELSE:                                                                  │
    │      create new AtomicInteger(burstLimit)  // 20 tokens                 │
    │      store in cache                                                     │
    │      return new AtomicInteger                                           │
    └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
    ┌─────────────────────────────────────────────────────────────────────────┐
    │  int remaining = burstTokens.decrementAndGet()                          │
    │                                                                          │
    │  IF remaining >= 0:                                                     │
    │      return TRUE   // Burst token consumed                              │
    │  ELSE:                                                                  │
    │      burstTokens.incrementAndGet()  // Restore (went negative)          │
    │      return FALSE  // Burst exhausted                                   │
    └─────────────────────────────────────────────────────────────────────────┘

After TTL (10 seconds):
    Cache entry expires → Next request gets fresh 20 burst tokens
```

---

## 6. Error Handling Strategies

### 6.1 Error Handling Matrix

```
┌─────────────────────┬─────────────────────┬─────────────────────────────────────┐
│ Error Type          │ Strategy            │ Implementation                       │
├─────────────────────┼─────────────────────┼─────────────────────────────────────┤
│ Redis Connection    │ FAIL-OPEN           │ Allow request, log error            │
│ Redis Timeout       │ FAIL-OPEN           │ Allow request, log warning          │
│ Lua Script Error    │ FAIL-OPEN           │ Allow request, alert on-call        │
│ Invalid Input       │ REJECT (400)        │ Return validation error             │
│ Internal Exception  │ FAIL-OPEN           │ Allow request, log stack trace      │
│ Circuit Open        │ USE BURST CACHE     │ Fall back to local cache            │
└─────────────────────┴─────────────────────┴─────────────────────────────────────┘
```

### 6.2 Circuit Breaker Pattern

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                          CIRCUIT BREAKER STATES                                  │
└─────────────────────────────────────────────────────────────────────────────────┘

          ┌─────────┐   5 failures   ┌──────────┐   30s timeout   ┌───────────┐
          │ CLOSED  │───────────────►│   OPEN   │────────────────►│ HALF-OPEN │
          └────┬────┘                └────┬─────┘                 └─────┬─────┘
               │                          │                             │
               │ ◄─────── success ────────┼──────── success ────────────┘
               │                          │                             │
               │                          │ ◄──────── failure ──────────┘
               │                          │
               │                          ▼
               │                   Use burst cache
               │                   or fail-open
               │
               ▼
         Normal Redis
          operations
```

---

## 7. Metrics and Observability

### 7.1 Metric Definitions

```java
// Timer: Rate limit check duration
Timer rateLimitTimer = Timer.builder("rate_limiter.check.duration")
    .description("Time to check rate limit")
    .publishPercentiles(0.5, 0.95, 0.99)
    .register(meterRegistry);

// Counter: Decisions by type
Counter.builder("rate_limiter.decision")
    .tag("result", "allowed")      // or "denied", "burst_allowed", "error"
    .description("Rate limit decisions")
    .register(meterRegistry);

// Timer: Redis operation latency
Timer redisTimer = Timer.builder("rate_limiter.redis.operation")
    .description("Redis operation latency")
    .publishPercentiles(0.5, 0.95, 0.99)
    .register(meterRegistry);

// Counter: Burst cache hits
Counter.builder("rate_limiter.burst.hit")
    .description("Requests allowed by burst cache")
    .register(meterRegistry);
```

### 7.2 Prometheus Metrics Output

```
# HELP rate_limiter_check_duration_seconds Time to check rate limit
# TYPE rate_limiter_check_duration_seconds summary
rate_limiter_check_duration_seconds{quantile="0.5"} 0.002
rate_limiter_check_duration_seconds{quantile="0.95"} 0.008
rate_limiter_check_duration_seconds{quantile="0.99"} 0.015
rate_limiter_check_duration_seconds_count 1000000
rate_limiter_check_duration_seconds_sum 2500.0

# HELP rate_limiter_decision_total Rate limit decisions
# TYPE rate_limiter_decision_total counter
rate_limiter_decision_total{result="allowed"} 850000
rate_limiter_decision_total{result="denied"} 130000
rate_limiter_decision_total{result="burst_allowed"} 18000
rate_limiter_decision_total{result="error"} 2000
```

---

## 8. Configuration Properties

### 8.1 RateLimitConfig Class

```java
@Data
@Configuration
@ConfigurationProperties(prefix = "rate-limit")
@Validated
public class RateLimitConfig {

    @Min(1)
    private int defaultLimit = 100;           // Tokens per window
    
    @Min(1)
    private int windowSeconds = 60;           // Window duration
    
    @Min(0)
    private int burstLimit = 20;              // Extra burst tokens
    
    @NotBlank
    private String keyPrefix = "rate_limit:"; // Redis key prefix
    
    private boolean burstCacheEnabled = true; // Enable local cache
    
    @Min(1)
    private int burstCacheTtlSeconds = 10;    // Cache TTL
    
    // Derived calculations
    public double getRefillRatePerSecond() {
        return (double) defaultLimit / windowSeconds;
    }
    
    public int getMaxBucketCapacity() {
        return defaultLimit + burstLimit;
    }
}
```

### 8.2 application.yml

```yaml
rate-limit:
  default-limit: 100
  window-seconds: 60
  burst-limit: 20
  key-prefix: "rate_limit:"
  burst-cache-enabled: true
  burst-cache-ttl-seconds: 10

spring:
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
      timeout: 2000ms
      lettuce:
        pool:
          max-active: 50
          max-idle: 10
          min-idle: 5
          max-wait: 1000ms

management:
  endpoints:
    web:
      exposure:
        include: health,prometheus,metrics
  metrics:
    export:
      prometheus:
        enabled: true
```

---

## 9. API Specifications

### 9.1 OpenAPI Specification

```yaml
openapi: 3.0.3
info:
  title: Rate Limiter API
  version: 1.0.0

paths:
  /rate-limit/check:
    post:
      summary: Check rate limit and consume token
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/RateLimitRequest'
      responses:
        '200':
          description: Request allowed
          headers:
            X-RateLimit-Limit:
              schema: { type: integer }
            X-RateLimit-Remaining:
              schema: { type: integer }
            X-RateLimit-Reset:
              schema: { type: integer }
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/RateLimitResponse'
        '429':
          description: Rate limit exceeded
          headers:
            Retry-After:
              schema: { type: integer }
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/RateLimitResponse'

components:
  schemas:
    RateLimitRequest:
      type: object
      required: [key]
      properties:
        key:
          type: string
          description: Unique identifier for rate limiting
        limit:
          type: integer
          minimum: 1
          description: Override default limit
        windowSeconds:
          type: integer
          minimum: 1
          description: Override default window
        tokensToConsume:
          type: integer
          minimum: 1
          default: 1
          
    RateLimitResponse:
      type: object
      properties:
        allowed:
          type: boolean
        remainingTokens:
          type: integer
        resetTime:
          type: integer
          format: int64
        limit:
          type: integer
        windowSeconds:
          type: integer
        error:
          type: string
```

---

## 10. Testing Strategy

### 10.1 Unit Test Coverage

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              TEST MATRIX                                         │
└─────────────────────────────────────────────────────────────────────────────────┘

TokenBucketAlgorithm Tests:
├── Token Consumption
│   ├── shouldAllowWhenBucketIsFull()
│   ├── shouldAllowWhenExactTokens()
│   ├── shouldDenyWhenNotEnoughTokens()
│   └── shouldConsumeMultipleTokens()
├── Token Refill
│   ├── shouldRefillTokensOverTime()
│   ├── shouldCapRefillAtMaxCapacity()
│   └── shouldHandlePartialSecondRefill()
├── Reset Time
│   ├── shouldReturnCurrentTimeWhenFull()
│   └── shouldCalculateResetTimeCorrectly()
└── Edge Cases
    ├── shouldHandleZeroTokensToConsume()
    ├── shouldHandleVerySmallWindow()
    └── shouldDenyRequestExceedingCapacity()

RateLimiterService Tests:
├── Rate Limit Check
│   ├── shouldAllowWhenRedisAllows()
│   ├── shouldCheckBurstCacheWhenRedisDenies()
│   ├── shouldDenyWhenBothExhausted()
│   └── shouldUseConfigDefaults()
├── Error Handling
│   ├── shouldFailOpenOnRedisError()
│   └── shouldFailOpenOnException()
└── Admin Operations
    ├── shouldResetBothStores()
    └── shouldReturnCorrectStatus()
```

### 10.2 Load Test Scenarios

```
Scenario 1: Concurrent Burst
  Threads: 50
  Requests: 1000 (simultaneous)
  Expected: ~120 allowed (100 + 20 burst)
  
Scenario 2: Multi-User
  Users: 10
  Requests per user: 150
  Expected: ~120 allowed per user

Scenario 3: Sustained Rate
  Duration: 10 seconds
  Rate: 5 req/sec (above limit)
  Expected: First burst allowed, then throttled
```

---

## 11. Deployment Checklist

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              DEPLOYMENT CHECKLIST                                │
└─────────────────────────────────────────────────────────────────────────────────┘

Pre-Deployment:
□ Redis cluster is healthy (3 masters, 3 replicas)
□ Connection pool settings are tuned
□ Lua script is loaded and cached (SCRIPT LOAD)
□ Prometheus scraping is configured
□ Alerts are set up for:
  □ High denial rate (>10%)
  □ Redis latency (>10ms P99)
  □ Error rate (>1%)

Deployment:
□ Rolling update (zero downtime)
□ Health checks passing
□ Readiness probe configured
□ Resource limits set (CPU: 500m, Mem: 512Mi)

Post-Deployment:
□ Verify metrics are being scraped
□ Check Grafana dashboard
□ Run smoke tests
□ Monitor error logs
□ Validate rate limiting is working
```

---

## 12. References

- Implementation: `rate-limiter-service/`
- HLD: `system-design/rate-limiter/HLD.md`
- Capacity Estimation: `system-design/rate-limiter/capacity-estimation.md`
- Redis Lua Documentation: https://redis.io/docs/manual/programmability/lua-api/
- Caffeine Cache: https://github.com/ben-manes/caffeine
