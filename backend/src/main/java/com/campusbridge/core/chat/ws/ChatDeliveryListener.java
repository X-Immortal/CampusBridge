package com.campusbridge.core.chat.ws;

import com.campusbridge.core.chat.event.ChatDelivery;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class ChatDeliveryListener {
    private final ChatSocket socket;

    @Async("chatDeliveries")
    @TransactionalEventListener
    public void deliver(ChatDelivery delivery) {
        socket.deliver(delivery);
    }
}
