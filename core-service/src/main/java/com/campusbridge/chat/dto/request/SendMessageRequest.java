package com.campusbridge.chat.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@Schema(description = "文字消息正文与来源")
public record SendMessageRequest(
        @NotBlank @Size(min = 1, max = 2000) String content,
        @Valid @Nullable MessageContext context) {
}
