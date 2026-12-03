package com.campusbridge.core.dto.request;

import com.campusbridge.core.enums.PostInteractionType;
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
