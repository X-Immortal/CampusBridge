package com.campusbridge.core.dto.view;

import com.campusbridge.core.entity.Message;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ConversationMessageView {
    private ConversationView conversation;
    private List<Message> messages;
}
