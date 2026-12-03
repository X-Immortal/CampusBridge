package com.campusbridge.core.chat.dto.request;

import com.campusbridge.core.chat.enums.MessageType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
@AllArgsConstructor
public class SendMessageRequest {
    @NotNull(message = "type is required")
    public MessageType type;

    @Size(max = 2000, message = "content is too long")
    public String content;

}
