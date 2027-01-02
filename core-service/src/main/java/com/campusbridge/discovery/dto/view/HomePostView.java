package com.campusbridge.discovery.dto.view;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record HomePostView(UUID id, UUID authorId, @Nullable String authorName, List<String> tags, String title,
        String content, Integer replyCount, Integer likeCount, LocalDateTime createdAt) {
}
