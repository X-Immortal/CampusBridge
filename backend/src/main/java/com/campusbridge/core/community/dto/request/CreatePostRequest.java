package com.campusbridge.core.community.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.community.enums.PostCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "帖子发布字段")
public record CreatePostRequest(@NotNull(message = "category is required") PostCategory category,
                                @NotBlank(message = "title is required")
                                @Size(max = 100, message = "title is too long") String title,
                                @NotBlank(message = "content is required")
                                @Size(max = 5000, message = "content is too long") String content) {
}
