package com.campusbridge.community.dto.request;

import com.campusbridge.community.enums.PostInteractionType;
import jakarta.validation.constraints.NotNull;

public record CreatePostInteractionRequest(@NotNull(message = "type is required") PostInteractionType type) {
}
