package com.campusbridge.core.chat.dto.request;

import com.campusbridge.core.common.enums.ContentItemType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateConversationRequest(@NotNull @Positive Long peerUserId, @Size(max = 2000) String initialMessage,
                                        ContentItemType contextType, @Positive Long contextId) {
}
