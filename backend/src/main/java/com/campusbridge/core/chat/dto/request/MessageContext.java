package com.campusbridge.core.chat.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.common.enums.ContentItemType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "消息关联的来源对象")
public record MessageContext(@NotNull ContentItemType type, @NotNull @Positive Long id) {
}
