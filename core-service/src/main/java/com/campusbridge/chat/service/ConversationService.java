package com.campusbridge.chat.service;

import com.campusbridge.chat.dto.request.CreateConversationRequest;
import com.campusbridge.chat.dto.request.SendMessageRequest;
import com.campusbridge.chat.dto.view.ConversationView;
import com.campusbridge.chat.dto.view.MessagePage;
import com.campusbridge.chat.dto.view.ReadAllConversationsView;
import com.campusbridge.chat.dto.view.MessageView;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.UnreadCountView;
import com.campusbridge.file.dto.view.FileContent;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public interface ConversationService {
    PagedResult<ConversationView> listConversations(Long userId, int page, int size);
    ConversationView getConversation(long userId, long id);
    ConversationView createConversation(Long userId, CreateConversationRequest request);
    MessagePage listMessages(Long userId, long id, Long beforeId, Long afterId, int size);
    MessageView sendMessage(Long userId, Long id, SendMessageRequest request, List<MultipartFile> files);
    FileContent readImage(Long userId, Long id, Long messageId, Long fileId);
    ConversationView markConversationRead(Long userId, Long id);
    ReadAllConversationsView markAllConversationsRead(Long userId);
    UnreadCountView getUnreadSummary(Long userId);
}
