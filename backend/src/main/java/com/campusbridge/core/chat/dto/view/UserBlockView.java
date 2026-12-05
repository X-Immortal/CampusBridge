package com.campusbridge.core.chat.dto.view;

import com.campusbridge.core.chat.entity.UserBlock;
import java.time.LocalDateTime;

public record UserBlockView(Long id, Long blockerId, Long blockedId, LocalDateTime createdAt) {
    public static UserBlockView from(UserBlock block) {
        return new UserBlockView(block.getId(), block.getBlockerId(), block.getBlockedId(), block.getCreatedAt());
    }
}
