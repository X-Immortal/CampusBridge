package com.campusbridge.core.chat.enums;

import com.campusbridge.core.common.ErrorCode;

public enum ChatWsErrorCode {
    INVALID_SIGNAL, CONVERSATION_NOT_FOUND, CONVERSATION_BLOCKED, INTERNAL_ERROR;

    public static ChatWsErrorCode from(ErrorCode errorCode) {
        return switch (errorCode) {
            case CONVERSATION_NOT_FOUND -> CONVERSATION_NOT_FOUND;
            case CONVERSATION_BLOCKED -> CONVERSATION_BLOCKED;
            default -> INTERNAL_ERROR;
        };
    }
}
