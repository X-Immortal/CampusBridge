package com.campusbridge.core.community.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "帖子编辑字段")
public record UpdatePostRequest(@NotBlank(message = "title is required")
                                @Size(max = 100, message = "title is too long") String title,
                                @NotBlank(message = "content is required")
                                @Size(max = 5000, message = "content is too long") String content) {
}
