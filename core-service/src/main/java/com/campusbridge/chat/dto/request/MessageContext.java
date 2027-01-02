package com.campusbridge.chat.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.chat.enums.MessageContextType;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

@Schema(description = "消息关联的来源对象")
public record MessageContext(@NotNull MessageContextType type, @NotNull UUID id) {
}
