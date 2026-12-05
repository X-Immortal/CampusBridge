package com.campusbridge.core.chat.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "新建或打开私聊的请求")
public record CreateConversationRequest(@NotNull @Positive Long peerUserId,
                                        @Size(min = 1, max = 2000) String initialMessage,
                                        @Valid MessageContext context) {
    public CreateConversationRequest {
        if (initialMessage != null) {
            initialMessage = initialMessage.strip();
        }
    }
}
