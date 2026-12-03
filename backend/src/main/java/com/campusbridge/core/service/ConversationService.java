package com.campusbridge.core.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.dto.request.CreateConversationRequest;
import com.campusbridge.core.dto.request.SendMessageRequest;
import com.campusbridge.core.dto.view.ConversationView;
import com.campusbridge.core.dto.view.ReadAllConversationsView;
import com.campusbridge.core.dto.view.UnreadCountView;
import com.campusbridge.core.entity.Message;

import com.campusbridge.core.file.FileContent;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

public interface ConversationService {
    PagedResult<ConversationView> listConversations(
            Long ownerId,
            Integer page,
            Integer size);

    ConversationView createConversation(
            Long ownerId,
            CreateConversationRequest request);

    PagedResult<Message> listMessages(
            Long ownerId,
            Long conversationId,
            Integer page,
            Integer size);

    Message sendMessage(Long senderId, Long conversationId, SendMessageRequest request);

    Message sendMessage(Long senderId, Long conversationId, SendMessageRequest request, List<MultipartFile> files);

    FileContent readImage(Long ownerId, Long conversationId, Long messageId);

    ConversationView markConversationRead(
            Long ownerId,
            Long conversationId);

    ReadAllConversationsView markAllConversationsRead(Long ownerId);

    UnreadCountView getUnreadSummary(Long ownerId);
}
