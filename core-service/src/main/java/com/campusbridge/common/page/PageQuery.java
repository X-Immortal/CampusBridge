package com.campusbridge.common.page;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Schema(description = "公共分页参数")
public class PageQuery {
    @Schema(description = "页码，从 1 开始", defaultValue = "1")
    @Min(1)
    private int page = 1;

    @Schema(description = "每页条数", defaultValue = "20")
    @Min(1)
    @Max(100)
    private int size = 20;
}
