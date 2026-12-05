package com.campusbridge.core.chat.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateConversationRequest(@NotNull @Positive Long peerUserId,
                                        @Size(min = 1, max = 2000) String initialMessage,
                                        @Valid MessageContext context) {
    public CreateConversationRequest {
        if (initialMessage != null) {
            initialMessage = initialMessage.strip();
        }
    }
}
