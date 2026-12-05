package com.campusbridge.core.community.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateReplyRequest(@Positive Long parentReplyId, @NotBlank(message = "content is required")
                                 @Size(max = 2000, message = "content is too long") String content) {
}
