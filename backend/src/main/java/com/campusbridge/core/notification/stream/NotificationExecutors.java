package com.campusbridge.core.notification.stream;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync
public class NotificationExecutors {
    @Bean
    ThreadPoolTaskExecutor notificationWrites() {
        return pool("notice-db-", 2, 4, 256);
    }

    @Bean
    ThreadPoolTaskExecutor notificationSends() {
        return pool("notice-sse-", 4, 12, 128);
    }

    private ThreadPoolTaskExecutor pool(String name, int core, int maximum, int queueSize) {
        var executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix(name);
        executor.setCorePoolSize(core);
        executor.setMaxPoolSize(maximum);
        executor.setQueueCapacity(queueSize);
        return executor;
    }
}
