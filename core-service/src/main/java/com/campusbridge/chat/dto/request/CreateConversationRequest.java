package com.campusbridge.chat.dto.request;

import com.campusbridge.chat.dto.MessageInput;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.jspecify.annotations.Nullable;

@Schema(description = "新建或打开私聊的请求")
public record CreateConversationRequest(
        @NotNull @Positive Long peerUserId,
        @Nullable @Size(min = 1, max = 2000) List<@NotNull @Valid MessageInput> initialMessage) {
}
