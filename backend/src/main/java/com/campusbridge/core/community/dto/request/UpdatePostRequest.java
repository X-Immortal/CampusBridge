package com.campusbridge.core.community.dto.request;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "帖子编辑字段")
public record UpdatePostRequest(@NotBlank(message = "title is required")
                                @Size(max = 100, message = "title is too long") String title,
                                @NotBlank(message = "content is required")
                                @Size(max = 5000, message = "content is too long") String content,
                                @ArraySchema(maxItems = 5, schema = @Schema(type = "string", minLength = 1,
                                        maxLength = 20), arraySchema = @Schema(description = "话题标签，去除首尾空白并去重"))
                                @Size(max = 5) @NotNull List<@NotBlank String> tags,
                                @Schema(description = "按显示顺序保留的本帖图片编号")
                                @Size(max = 9) List<@NotNull @Positive Long> keepFileIds) {
}
