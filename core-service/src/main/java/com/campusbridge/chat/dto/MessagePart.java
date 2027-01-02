package com.campusbridge.chat.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "私信正文片段，引用只传对象标识", oneOf = {
        MessagePart.Text.class, MessagePart.Task.class, MessagePart.Post.class,
        MessagePart.User.class, MessagePart.Reply.class, MessagePart.Image.class
})
public sealed interface MessagePart {
    String preview();

    // 仅在 Jackson 中声明子类型，避免 OpenAPI 将 oneOf 分支反向继承自身。
    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.EXISTING_PROPERTY, property = "type")
    @JsonSubTypes({
            @JsonSubTypes.Type(value = MessagePart.Text.class, name = "text"),
            @JsonSubTypes.Type(value = MessagePart.Task.class, name = "task"),
            @JsonSubTypes.Type(value = MessagePart.Post.class, name = "post"),
            @JsonSubTypes.Type(value = MessagePart.User.class, name = "user"),
            @JsonSubTypes.Type(value = MessagePart.Reply.class, name = "reply"),
            @JsonSubTypes.Type(value = MessagePart.Image.class, name = "image")
    })
    interface JsonTypes {}

    sealed interface Inline extends MessagePart, MessageInput {}

    @Schema(name = "MessageImage")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Image(@NotNull @Positive Long fileId,
                 @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String imageUrl) implements MessagePart {
        @JsonProperty("type")
        @Schema(allowableValues = "image", requiredMode = Schema.RequiredMode.REQUIRED)
        public String type() { return "image"; }

        @Override
        public String preview() { return "[图片]"; }
    }

    @Schema(name = "MessageText")
    record Text(@NotNull @Size(min = 1, max = 2000) String text) implements Inline {
        @JsonProperty("type")
        @Schema(allowableValues = "text", requiredMode = Schema.RequiredMode.REQUIRED)
        public String type() { return "text"; }

        @Override
        public String preview() { return text; }
    }

    @Schema(name = "MessageTask")
    record Task(@NotNull @Positive Long taskId) implements Inline {
        @JsonProperty("type")
        @Schema(allowableValues = "task", requiredMode = Schema.RequiredMode.REQUIRED)
        public String type() { return "task"; }

        @Override
        public String preview() { return "[任务]"; }
    }

    @Schema(name = "MessagePost")
    record Post(@NotNull @Positive Long postId) implements Inline {
        @JsonProperty("type")
        @Schema(allowableValues = "post", requiredMode = Schema.RequiredMode.REQUIRED)
        public String type() { return "post"; }

        @Override
        public String preview() { return "[帖子]"; }
    }

    @Schema(name = "MessageUser")
    record User(@NotNull @Positive Long userId) implements Inline {
        @JsonProperty("type")
        @Schema(allowableValues = "user", requiredMode = Schema.RequiredMode.REQUIRED)
        public String type() { return "user"; }

        @Override
        public String preview() { return "[同学]"; }
    }

    @Schema(name = "MessageReply")
    record Reply(@NotNull @Positive Long postId, @NotNull @Positive Long replyId) implements Inline {
        @JsonProperty("type")
        @Schema(allowableValues = "reply", requiredMode = Schema.RequiredMode.REQUIRED)
        public String type() { return "reply"; }

        @Override
        public String preview() { return "[回复]"; }
    }
}
