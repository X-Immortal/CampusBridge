package com.campusbridge.core.discovery.dto.view;

import com.campusbridge.core.community.enums.PostCategory;

import java.time.LocalDateTime;

public record HomePostView(Long id, Long authorId, String authorName, PostCategory category, String title,
        String content, Integer replyCount, Integer likeCount, LocalDateTime createdAt) {
}
