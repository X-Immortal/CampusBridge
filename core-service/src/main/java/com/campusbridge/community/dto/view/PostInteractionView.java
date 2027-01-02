package com.campusbridge.community.dto.view;

import com.campusbridge.community.entity.PostInteraction;
import com.campusbridge.community.enums.InteractionTargetType;
import com.campusbridge.community.enums.PostInteractionType;
import java.time.LocalDateTime;
import java.util.UUID;

public record PostInteractionView(UUID id, UUID userId, InteractionTargetType targetType, UUID targetId,
                                  PostInteractionType type, LocalDateTime createdAt) {
    public static PostInteractionView from(PostInteraction interaction) {
        return new PostInteractionView(interaction.getId(), interaction.getUserId(), interaction.getTargetType(),
                interaction.getTargetId(), interaction.getType(), interaction.getCreatedAt());
    }
}
