package com.microservicio.usuarios.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Configuración del pool de hilos para procesamiento asíncrono.
 * Define tanto el ThreadPoolTaskExecutor para @Async de Spring
 * como un ExecutorService personalizado para CompletableFuture.
 */
@Configuration
@EnableAsync
public class AsyncConfig implements AsyncConfigurer {

    private static final Logger log = LoggerFactory.getLogger(AsyncConfig.class);

    @Value("${async.executor.core-pool-size:5}")
    private int corePoolSize;

    @Value("${async.executor.max-pool-size:10}")
    private int maxPoolSize;

    @Value("${async.executor.queue-capacity:25}")
    private int queueCapacity;

    @Value("${async.executor.thread-name-prefix:async-usuario-}")
    private String threadNamePrefix;

    /**
     * ThreadPoolTaskExecutor principal para métodos @Async de Spring.
     * Este es el executor que Spring usa cuando encuentra @Async sin nombre específico.
     */
    @Bean(name = "taskExecutor")
    @Override
    public Executor getAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix(threadNamePrefix);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();

        log.info("ThreadPoolTaskExecutor configurado: corePool={}, maxPool={}, queue={}",
                corePoolSize, maxPoolSize, queueCapacity);
        return executor;
    }

    /**
     * ExecutorService personalizado con pool fijo de 5 hilos.
     * Utilizado directamente por AsyncUserProcessor para CompletableFuture.
     */
    @Bean(name = "usuarioExecutorService")
    public ExecutorService usuarioExecutorService() {
        log.info("Creando ExecutorService con pool fijo de 5 hilos");
        return Executors.newFixedThreadPool(5, runnable -> {
            Thread thread = new Thread(runnable);
            thread.setName("usuario-pool-" + thread.getId());
            thread.setDaemon(false);
            return thread;
        });
    }
}
