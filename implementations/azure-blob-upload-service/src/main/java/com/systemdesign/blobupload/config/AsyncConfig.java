package com.systemdesign.blobupload.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Async Configuration for parallel file uploads
 * 
 * This configuration enables asynchronous processing using a thread pool
 * optimized for I/O-bound operations like file uploads to Azure Blob Storage.
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    @Value("${upload.async.core-pool-size:10}")
    private int corePoolSize;

    @Value("${upload.async.max-pool-size:50}")
    private int maxPoolSize;

    @Value("${upload.async.queue-capacity:500}")
    private int queueCapacity;

    @Value("${upload.async.thread-name-prefix:async-upload-}")
    private String threadNamePrefix;

    /**
     * Thread pool executor for async file uploads
     * 
     * Configuration considerations:
     * - Core pool size: Base threads always available
     * - Max pool size: Maximum threads under heavy load
     * - Queue capacity: Pending tasks before creating new threads
     * - Rejection policy: CallerRuns ensures no task is lost
     */
    @Bean(name = "uploadTaskExecutor")
    public Executor uploadTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix(threadNamePrefix);
        
        // CallerRunsPolicy: If queue is full, the calling thread executes the task
        // This provides backpressure and prevents task loss
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        
        // Wait for tasks to complete on shutdown
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        
        executor.initialize();
        return executor;
    }

    /**
     * Dedicated executor for batch processing operations
     */
    @Bean(name = "batchTaskExecutor")
    public Executor batchTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(20);
        executor.setQueueCapacity(1000);
        executor.setThreadNamePrefix("batch-upload-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(120);
        executor.initialize();
        return executor;
    }
}

