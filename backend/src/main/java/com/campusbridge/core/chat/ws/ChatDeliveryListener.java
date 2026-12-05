package com.campusbridge.core.chat.ws;

import com.campusbridge.core.chat.event.ChatDelivery;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Slf4j
public class ChatDeliveryListener {
    private final ChatSocket socket;
    private final Executor deliveries;

    public ChatDeliveryListener(ChatSocket socket, @Qualifier("chatDeliveries") Executor deliveries) {
        this.socket = socket;
        this.deliveries = deliveries;
    }

    @TransactionalEventListener
    public void deliver(ChatDelivery delivery) {
        try {
            deliveries.execute(() -> socket.deliver(delivery));
        } catch (RejectedExecutionException ex) {
            log.warn("私聊推送队列已满，用户 {} 可通过历史接口补拉", delivery.recipient(), ex);
        }
    }
}
