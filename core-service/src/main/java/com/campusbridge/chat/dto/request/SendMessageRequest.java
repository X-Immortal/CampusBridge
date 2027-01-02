package com.campusbridge.chat.dto.request;

import com.campusbridge.chat.dto.MessageInput;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "文字与引用合计最多 2000 字，每个引用计一字。最多 9 张图片，按下标与上传文件一一对应")
public record SendMessageRequest(
        @NotNull @Size(min = 1, max = 2009) List<@NotNull @Valid MessageInput> content) {
}
