package com.campusbridge.chat.dto.ws;

import com.campusbridge.chat.enums.ChatSignalType;
import com.campusbridge.chat.enums.ChatWsErrorCode;
import com.fasterxml.jackson.annotation.JsonProperty;

public sealed interface ChatSignalResponse {
    @JsonProperty("type")
    ChatSignalType type();

    record Presence(long conversationId, long userId, boolean online) implements ChatSignalResponse {
        @Override
        public ChatSignalType type() {
            return ChatSignalType.PRESENCE;
        }
    }

    record Typing(long conversationId, long userId, boolean typing) implements ChatSignalResponse {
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
