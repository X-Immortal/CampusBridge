package com.campusbridge.core.chat.dto.ws;

import com.campusbridge.core.chat.enums.ChatSignalType;

public record ChatSignalRequest(ChatSignalType type, long conversationId, Boolean typing) {
    public ChatSignalRequest {
        if (type == null || type == ChatSignalType.ERROR || conversationId <= 0) {
            throw new IllegalArgumentException("无效的私聊信令");
        }
        if (typing == null) {
            typing = true;
        }
    }
}
