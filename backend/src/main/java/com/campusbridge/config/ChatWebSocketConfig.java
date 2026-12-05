package com.campusbridge.config;

import com.campusbridge.core.chat.ws.ChatHandshake;
import com.campusbridge.core.chat.ws.ChatSocket;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class ChatWebSocketConfig implements WebSocketConfigurer {
    private final ChatSocket socket;
    private final ChatHandshake handshake;

    @Bean
    ThreadPoolTaskExecutor chatDeliveries() {
        var pool = new ThreadPoolTaskExecutor();
        pool.setThreadNamePrefix("chat-ws-");
        pool.setCorePoolSize(2);
        pool.setMaxPoolSize(4);
        pool.setQueueCapacity(256);
        return pool;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(socket, "/ws/chat").addInterceptors(handshake);
    }
}
