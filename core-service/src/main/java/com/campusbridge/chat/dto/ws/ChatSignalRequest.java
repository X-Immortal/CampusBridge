package com.campusbridge.chat.dto.ws;

import com.campusbridge.chat.enums.ChatSignalType;
import java.util.UUID;

public record ChatSignalRequest(ChatSignalType type, UUID conversationId, Boolean typing) {
    public ChatSignalRequest {
        if (type == null || type == ChatSignalType.ERROR || conversationId == null) {
            throw new IllegalArgumentException("无效的私聊信令");
        }
        if (typing == null) {
            typing = true;
        }
    }
}
