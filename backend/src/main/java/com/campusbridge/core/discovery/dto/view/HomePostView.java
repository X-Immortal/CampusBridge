package com.campusbridge.core.discovery.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

public record HomePostView(Long id, Long authorId, String authorName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> tags,
        String title,
        String content, Integer replyCount, Integer likeCount, LocalDateTime createdAt) {
}
