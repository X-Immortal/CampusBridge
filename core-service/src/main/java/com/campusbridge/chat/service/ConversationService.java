package com.campusbridge.chat.service;

import com.campusbridge.chat.dto.request.CreateConversationRequest;
import com.campusbridge.chat.dto.request.MessageContext;
import com.campusbridge.chat.dto.request.SendMessageRequest;
import com.campusbridge.chat.dto.view.ConversationView;
import com.campusbridge.chat.dto.view.MessagePage;
import com.campusbridge.chat.dto.view.ReadAllConversationsView;
import com.campusbridge.chat.dto.view.MessageView;
import com.campusbridge.common.PagedResult;
import com.campusbridge.common.dto.view.UnreadCountView;
import com.campusbridge.file.dto.view.FileContent;
import org.springframework.web.multipart.MultipartFile;

public interface ConversationService {
    PagedResult<ConversationView> listConversations(Long userId, int page, int size);
    ConversationView getConversation(long userId, long id);
    ConversationView createConversation(Long userId, CreateConversationRequest request);
    MessagePage listMessages(Long userId, long id, Long beforeId, Long afterId, int size);
    MessageView sendMessage(Long userId, Long id, SendMessageRequest request);
    MessageView sendImageMessage(Long userId, Long id, MultipartFile file, MessageContext context);
    FileContent readImage(Long userId, Long id, Long messageId);
    ConversationView markConversationRead(Long userId, Long id);
    ReadAllConversationsView markAllConversationsRead(Long userId);
    UnreadCountView getUnreadSummary(Long userId);
}
