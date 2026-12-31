package com.campusbridge.community.dto.request;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.hibernate.validator.constraints.CodePointLength;
import org.jspecify.annotations.Nullable;

@Schema(description = "帖子发布字段")
public record CreatePostRequest(@NotBlank @Size(min = 1, max = 100) String title,
                                @NotBlank @Size(min = 1, max = 5000) String content,
                                @ArraySchema(maxItems = 5, schema = @Schema(type = "string", minLength = 1,
                                        maxLength = 20), arraySchema = @Schema(description = "话题标签，去除首尾空白并去重"))
                                @Size(max = 5) @Nullable List<@NotBlank @CodePointLength(max = 20) String> tags) {
    public CreatePostRequest {
        tags = PostTags.strip(tags);
    }
}
