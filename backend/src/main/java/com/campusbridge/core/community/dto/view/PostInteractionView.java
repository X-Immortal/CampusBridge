package com.campusbridge.core.community.dto.view;

import com.campusbridge.core.community.entity.PostInteraction;
import com.campusbridge.core.community.enums.InteractionTargetType;
import com.campusbridge.core.community.enums.PostInteractionType;
import java.time.LocalDateTime;

public record PostInteractionView(Long id, Long userId, InteractionTargetType targetType, Long targetId,
                                  PostInteractionType type, LocalDateTime createdAt) {
    public static PostInteractionView from(PostInteraction interaction) {
        return new PostInteractionView(interaction.getId(), interaction.getUserId(), interaction.getTargetType(),
                interaction.getTargetId(), interaction.getType(), interaction.getCreatedAt());
    }
}
