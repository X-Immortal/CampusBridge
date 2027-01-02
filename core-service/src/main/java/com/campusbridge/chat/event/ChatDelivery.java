package com.campusbridge.chat.event;

import com.campusbridge.chat.dto.view.MessageView;
import com.campusbridge.chat.enums.ChatDeliveryType;
import java.util.UUID;

public record ChatDelivery(UUID recipient, ChatDeliveryType type, UUID conversationId, UUID actorId,
                           long sequence, MessageView message) {
    public static ChatDelivery sent(UUID recipient, MessageView message) {
        return new ChatDelivery(recipient, ChatDeliveryType.MESSAGE, message.conversationId(), message.senderId(),
                message.sequence(), message);
    }

    public static ChatDelivery read(UUID recipient, UUID conversationId, UUID actor, long latest) {
        return new ChatDelivery(recipient, ChatDeliveryType.READ, conversationId, actor, latest, null);
    }
}
