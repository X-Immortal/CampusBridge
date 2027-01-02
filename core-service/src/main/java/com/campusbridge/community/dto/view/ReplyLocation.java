package com.campusbridge.community.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(description = "回复在公开讨论中的位置，偏移量从 0 开始，一级回复没有楼内偏移量")
public record ReplyLocation(UUID rootId, long rootOffset, @Nullable Long childOffset) {
}
