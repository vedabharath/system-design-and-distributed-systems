package com.ratelimiter.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.scripting.support.ResourceScriptSource;

import java.util.List;

/**
 * Redis Configuration for Rate Limiter
 * 
 * Why Redis for Rate Limiting?
 * 1. Distributed State: Multiple service instances can share rate limit state
 * 2. Atomic Operations: Lua scripts ensure thread-safe token updates
 * 3. High Performance: In-memory storage with sub-millisecond latency
 * 4. TTL Support: Automatic cleanup of expired rate limit entries
 * 5. Persistence: Optional durability for rate limit state
 * 
 * Redis Data Model:
 * - Key: rate_limit:{apiKey}
 * - Value: JSON with tokens and last_refill_timestamp
 * - TTL: Set to window duration to auto-cleanup stale entries
 */
@Configuration
public class RedisConfig {

    /**
     * Configure RedisTemplate with proper serializers.
     * 
     * - Keys: String serializer for readable keys
     * - Values: JSON serializer for structured data
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        
        // Use String serializer for keys - makes debugging easier
        template.setKeySerializer(new StringRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());
        
        // Use JSON serializer for values - supports complex objects
        template.setValueSerializer(new GenericJackson2JsonRedisSerializer());
        template.setHashValueSerializer(new GenericJackson2JsonRedisSerializer());
        
        template.afterPropertiesSet();
        return template;
    }

    /**
     * Redis Lua script for atomic token bucket operations.
     * 
     * Why Lua Scripts?
     * - Atomic execution: The entire script runs without interruption
     * - No race conditions: Other clients cannot modify data mid-operation
     * - Reduced round-trips: Single network call for complex operations
     * - Server-side execution: Logic runs on Redis, not the client
     * 
     * The script handles:
     * 1. Token refill based on elapsed time
     * 2. Token consumption
     * 3. Return of remaining tokens and reset time
     */
    @Bean
    public DefaultRedisScript<List> tokenBucketScript() {
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("scripts/token_bucket.lua")));
        script.setResultType(List.class);
        return script;
    }
}

