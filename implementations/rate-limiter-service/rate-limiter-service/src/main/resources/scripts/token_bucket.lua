--[[
    Token Bucket Rate Limiter - Redis Lua Script

    This script performs atomic token bucket operations in Redis.

    WHY LUA SCRIPTS?
    ================
    1. ATOMICITY: The entire script executes without interruption
       - No other Redis commands can run in the middle
       - Prevents race conditions between read and write

    2. RACE CONDITION PREVENTION:
       - Without Lua: Client reads tokens, calculates, writes back
       - Problem: Another client might modify tokens between read/write
       - With Lua: Read-calculate-write happens atomically on Redis server

    3. REDUCED NETWORK ROUND-TRIPS:
       - Without Lua: Multiple commands = multiple network calls
       - With Lua: Single network call for entire operation

    4. SERVER-SIDE EXECUTION:
       - Logic runs on Redis server, not client
       - Reduces client-side complexity
       - Consistent behavior across all clients

    DISTRIBUTED COORDINATION:
    =========================
    - All service instances call the same Redis
    - Redis ensures only one operation runs at a time (single-threaded)
    - No distributed locks needed - Lua atomicity handles it
    - State is consistent across all instances

    ARGUMENTS:
    ==========
    KEYS[1] - Rate limit key (e.g., "rate_limit:user123")
    ARGV[1] - Max tokens (bucket capacity)
    ARGV[2] - Window seconds (refill period)
    ARGV[3] - Tokens to consume
    ARGV[4] - Current timestamp (milliseconds)

    RETURNS:
    ========
    {allowed (0/1), remaining_tokens, reset_time_ms}
]]

-- Parse arguments
local key = KEYS[1]
local max_tokens = tonumber(ARGV[1])
local window_seconds = tonumber(ARGV[2])
local tokens_to_consume = tonumber(ARGV[3])
local now_ms = tonumber(ARGV[4])

-- Calculate refill rate (tokens per millisecond)
local refill_rate = max_tokens / (window_seconds * 1000)

-- Get current bucket state from Redis
local bucket = redis.call('HMGET', key, 'tokens', 'last_refill_ms')
local current_tokens = tonumber(bucket[1])
local last_refill_ms = tonumber(bucket[2])

-- Initialize new bucket if doesn't exist
if current_tokens == nil then
    current_tokens = max_tokens
    last_refill_ms = now_ms
end

-- Calculate elapsed time and tokens to refill
local elapsed_ms = now_ms - last_refill_ms
local tokens_to_add = elapsed_ms * refill_rate

-- Refill tokens (capped at max capacity)
-- This implements the gradual refill aspect of token bucket
current_tokens = math.min(current_tokens + tokens_to_add, max_tokens)

-- Check if request is allowed
local allowed = 0
if current_tokens >= tokens_to_consume then
    -- Consume tokens
    current_tokens = current_tokens - tokens_to_consume
    allowed = 1
end

-- Calculate reset time (when bucket will be full)
local tokens_needed = max_tokens - current_tokens
local ms_until_full = tokens_needed / refill_rate
local reset_time_ms = now_ms + ms_until_full

-- Save updated state to Redis
-- HSET is atomic - updates both fields together
redis.call('HSET', key, 'tokens', current_tokens, 'last_refill_ms', now_ms)

-- Set TTL to auto-cleanup stale entries
-- TTL = 2x window to handle edge cases
redis.call('EXPIRE', key, window_seconds * 2)

-- Return result: {allowed, remaining_tokens, reset_time}
return {allowed, math.floor(current_tokens), reset_time_ms}

