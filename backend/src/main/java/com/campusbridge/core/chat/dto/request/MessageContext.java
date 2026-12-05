package com.campusbridge.core.chat.dto.request;

import com.campusbridge.core.common.enums.ContentItemType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record MessageContext(@NotNull ContentItemType type, @NotNull @Positive Long id) {
}
