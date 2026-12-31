package com.campusbridge.community.dto.request;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.hibernate.validator.constraints.CodePointLength;
import org.jspecify.annotations.Nullable;

@Schema(description = "帖子编辑字段")
public record UpdatePostRequest(@NotBlank @Size(min = 1, max = 100) String title,
                                @NotBlank @Size(min = 1, max = 5000) String content,
                                @ArraySchema(maxItems = 5, schema = @Schema(type = "string", minLength = 1,
                                        maxLength = 20), arraySchema = @Schema(description = "话题标签，去除首尾空白并去重"))
                                @Size(max = 5) @NotNull List<@NotBlank @CodePointLength(max = 20) String> tags,
                                @Schema(description = "按显示顺序保留的本帖图片编号")
                                @Size(max = 9) @Nullable List<@NotNull @Positive Long> keepFileIds) {
    public UpdatePostRequest {
        tags = PostTags.strip(tags);
    }
}
