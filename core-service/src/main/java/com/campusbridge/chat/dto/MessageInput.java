package com.campusbridge.chat.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "发送片段，图片用本次上传的文件下标", oneOf = {
        MessagePart.Text.class, MessagePart.Task.class, MessagePart.Post.class,
        MessagePart.User.class, MessagePart.Reply.class, MessageInput.Upload.class
})
public sealed interface MessageInput permits MessagePart.Inline, MessageInput.Upload {

    // 仅在 Jackson 中声明子类型，避免 OpenAPI 将 oneOf 分支反向继承自身。
    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.EXISTING_PROPERTY, property = "type")
    @JsonSubTypes({
            @JsonSubTypes.Type(value = MessagePart.Text.class, name = "text"),
            @JsonSubTypes.Type(value = MessagePart.Task.class, name = "task"),
            @JsonSubTypes.Type(value = MessagePart.Post.class, name = "post"),
            @JsonSubTypes.Type(value = MessagePart.User.class, name = "user"),
            @JsonSubTypes.Type(value = MessagePart.Reply.class, name = "reply"),
            @JsonSubTypes.Type(value = MessageInput.Upload.class, name = "image")
    })
    interface JsonTypes {}

    @Schema(name = "MessageUpload")
    record Upload(@NotNull @Min(0) @Max(8) Integer index) implements MessageInput {
        @JsonProperty("type")
        @Schema(allowableValues = "image", requiredMode = Schema.RequiredMode.REQUIRED)
        public String type() { return "image"; }
    }
}
