package com.campusbridge.service;

import com.campusbridge.common.PagedResult;
import com.campusbridge.dto.request.CreateConversationRequest;
import com.campusbridge.dto.request.SendMessageRequest;
import com.campusbridge.dto.view.ConversationView;
import com.campusbridge.dto.view.ReadAllConversationsView;
import com.campusbridge.dto.view.UnreadCountView;
import com.campusbridge.entity.Message;

import com.campusbridge.file.FileContent;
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
