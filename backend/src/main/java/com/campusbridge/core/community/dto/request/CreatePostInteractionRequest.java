package com.campusbridge.core.community.dto.request;

import com.campusbridge.core.community.enums.PostInteractionType;
import jakarta.validation.constraints.NotNull;

public record CreatePostInteractionRequest(@NotNull(message = "type is required") PostInteractionType type) {
}
