package com.campusbridge.core.chat.dto.request;

import com.campusbridge.core.chat.enums.MessageType;
import com.campusbridge.core.common.enums.ContentItemType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record SendMessageRequest(@NotNull MessageType type, @Size(max = 2000) String content,
                                 ContentItemType contextType, @Positive Long contextId) {
}
