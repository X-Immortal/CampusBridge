package com.campusbridge.community.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(description = "帖子回复字段")
public record CreateReplyRequest(
        @Nullable UUID parentReplyId,
        @NotBlank @Size(min = 1, max = 2000) String content) {
}
