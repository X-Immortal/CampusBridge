package com.campusbridge.core.community.dto.request;

import com.campusbridge.core.community.enums.PostInteractionType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreatePostInteractionRequest {
    @NotNull(message = "type is required")
    public PostInteractionType type;
}
