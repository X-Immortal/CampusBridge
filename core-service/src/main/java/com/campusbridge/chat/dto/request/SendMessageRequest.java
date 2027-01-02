package com.campusbridge.chat.dto.request;

import com.campusbridge.chat.dto.MessagePart;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "按顺序发送文字与引用，合计最多 2000 字，每个引用计一字")
public record SendMessageRequest(
        @NotNull @Size(min = 1, max = 2000) List<@NotNull @Valid MessagePart> content) {
}
