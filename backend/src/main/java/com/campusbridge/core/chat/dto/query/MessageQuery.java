package com.campusbridge.core.chat.dto.query;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MessageQuery {
    @Positive
    private Long beforeId;

    @PositiveOrZero
    private Long afterId;

    @Min(1)
    @Max(100)
    private int size = 20;
}
