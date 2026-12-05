package com.campusbridge.core.chat.event;

import com.campusbridge.core.chat.dto.view.MessageView;

public record ChatDelivery(long recipient, String type, long conversationId, long actorId, long messageId,
                           MessageView message) {
    public static ChatDelivery sent(long recipient, MessageView message) {
        return new ChatDelivery(recipient, "MESSAGE", message.conversationId(), message.senderId(),
                message.id(), message);
    }

    public static ChatDelivery read(long recipient, long conversationId, long actor, long latest) {
        return new ChatDelivery(recipient, "READ", conversationId, actor, latest, null);
    }
}
