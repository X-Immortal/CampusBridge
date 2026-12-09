package com.campusbridge.core.chat.dto.view;

import java.time.LocalDateTime;

public record UserBlockView(Long id, Long blockerId, Long blockedId, String blockedNickname,
                            String blockedAvatarUrl, LocalDateTime createdAt) {
}
