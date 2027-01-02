package com.campusbridge.chat.dto.ws;

import com.campusbridge.chat.enums.ChatSignalType;
import com.campusbridge.chat.enums.ChatWsErrorCode;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;

public sealed interface ChatSignalResponse {
    @JsonProperty("type")
    ChatSignalType type();

    record Presence(UUID conversationId, UUID userId, boolean online) implements ChatSignalResponse {
        @Override
        public ChatSignalType type() {
            return ChatSignalType.PRESENCE;
        }
    }

    record Typing(UUID conversationId, UUID userId, boolean typing) implements ChatSignalResponse {
        @Override
        public ChatSignalType type() {
            return ChatSignalType.TYPING;
        }
    }

    record Error(ChatWsErrorCode code) implements ChatSignalResponse {
        @Override
        public ChatSignalType type() {
            return ChatSignalType.ERROR;
        }
    }
}
