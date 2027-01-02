package com.campusbridge.chat.dto.query;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MessageQuery {
    @Schema(description = "向前翻页的会话内消息序号，不包含该条消息")
    @Positive
    private Long beforeSequence;

    @Schema(description = "补拉该序号之后的消息，0 表示从首条开始")
    @PositiveOrZero
    private Long afterSequence;

    @Min(1)
    @Max(100)
    private int size = 20;
}
