package com.campusbridge.core.chat.event;

import com.campusbridge.core.chat.entity.Message;

public record ChatDelivery(long recipient, String type, long conversationId, long actorId, long messageId,
                           Message message) {
    public static ChatDelivery sent(long recipient, Message message) {
        return new ChatDelivery(recipient, "MESSAGE", message.getConversationId(), message.getSenderId(),
                message.getId(), message);
    }

    public static ChatDelivery read(long recipient, long conversationId, long actor, long latest) {
        return new ChatDelivery(recipient, "READ", conversationId, actor, latest, null);
    }
}
