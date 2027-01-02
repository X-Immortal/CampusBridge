package com.campusbridge.chat.service;

import com.campusbridge.chat.dto.request.CreateConversationRequest;
import com.campusbridge.chat.dto.request.MessageContext;
import com.campusbridge.chat.dto.request.SendMessageRequest;
import com.campusbridge.chat.dto.view.ConversationView;
import com.campusbridge.chat.dto.view.MessagePage;
import com.campusbridge.chat.dto.view.ReadAllConversationsView;
import com.campusbridge.chat.dto.view.MessageView;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.UnreadCountView;
import com.campusbridge.file.dto.view.FileContent;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

public interface ConversationService {
    PagedResult<ConversationView> listConversations(UUID userId, int page, int size);
    ConversationView getConversation(UUID userId, UUID id);
    ConversationView createConversation(UUID userId, CreateConversationRequest request);
    MessagePage listMessages(UUID userId, UUID id, Long beforeSequence, Long afterSequence, int size);
    MessageView sendMessage(UUID userId, UUID id, SendMessageRequest request);
    MessageView sendImageMessage(UUID userId, UUID id, MultipartFile file, MessageContext context);
    FileContent readImage(UUID userId, UUID id, UUID messageId);
    ConversationView markConversationRead(UUID userId, UUID id);
    ReadAllConversationsView markAllConversationsRead(UUID userId);
    UnreadCountView getUnreadSummary(UUID userId);
}
