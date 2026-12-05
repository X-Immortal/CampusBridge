package com.campusbridge.core.community.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "帖子回复字段")
public record CreateReplyRequest(@Positive Long parentReplyId, @NotBlank(message = "content is required")
                                 @Size(max = 2000, message = "content is too long") String content) {
}
