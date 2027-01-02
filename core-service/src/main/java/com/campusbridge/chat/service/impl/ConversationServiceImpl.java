package com.campusbridge.chat.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.chat.dto.request.CreateConversationRequest;
import com.campusbridge.chat.dto.request.MessageContext;
import com.campusbridge.chat.dto.request.SendMessageRequest;
import com.campusbridge.chat.dto.view.ConversationView;
import com.campusbridge.chat.dto.view.MessagePage;
import com.campusbridge.chat.dto.view.MessageView;
import com.campusbridge.chat.dto.view.ReadAllConversationsView;
import com.campusbridge.chat.entity.Conversation;
import com.campusbridge.chat.entity.Message;
import com.campusbridge.chat.enums.MessageType;
import com.campusbridge.chat.event.ChatDelivery;
import com.campusbridge.chat.mapper.ConversationMapper;
import com.campusbridge.chat.mapper.MessageMapper;
import com.campusbridge.chat.service.ChatAccess;
import com.campusbridge.chat.service.ConversationService;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.UnreadCountView;
import com.campusbridge.chat.enums.MessageContextType;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.service.FileService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class ConversationServiceImpl implements ConversationService {
    private final ConversationMapper conversations;
    private final MessageMapper messages;
    private final ChatAccess access;
    private final FileService files;
    private final ApplicationEventPublisher events;
    private final ApiPaths apiPaths;

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<ConversationView> listConversations(UUID userId, int page, int size) {
        var result = conversations.list(new Page<>(page, size), userId);
        return new PagedResult<>(result.getRecords().stream().map(row -> row.toView(apiPaths)).toList(),
                page, size, result.getTotal());
    }

    @Override
    public ConversationView getConversation(UUID userId, UUID id) {
        var row = conversations.view(id, userId);
        if (row == null) {
            throw new BusinessException(ErrorCode.CONVERSATION_NOT_FOUND);
        }
        return row.toView(apiPaths);
    }

    @Override
    public ConversationView createConversation(UUID userId, CreateConversationRequest request) {
        UUID peer = request.peerUserId();
        var conversation = access.lockPair(userId, peer);
        access.checkBlocks(userId, peer);
        UUID id = conversation.getId();
        if (!conversations.hasParticipant(id, userId)) {
            if (conversations.addParticipants(id, conversation.getUserAId(), conversation.getUserBId()) != 2) {
                throw new IllegalStateException("私聊会话参与者创建失败");
            }
            conversations.activate(id);
        }
        if (request.initialMessage() != null || request.context() != null) {
            String content = request.initialMessage();
            if (content == null) {
                content = request.context().type() == MessageContextType.POST ? "来自帖子" : "来自任务";
            }
            append(conversation, userId, MessageType.TEXT, content, null, request.context());
        }
        return getConversation(userId, id);
    }

    @Override
    public MessageView sendMessage(UUID sender, UUID id, SendMessageRequest request) {
        Conversation conversation = lockConversationForSend(id, sender);
        return append(conversation, sender, MessageType.TEXT, request.content().strip(), null, request.context());
    }

    @Override
    public MessageView sendImageMessage(UUID sender, UUID id, MultipartFile upload, MessageContext context) {
        Conversation conversation = lockConversationForSend(id, sender);
        UUID fileId = files.save(sender, FilePurpose.MESSAGE, upload).getId();
        return append(conversation, sender, MessageType.IMAGE, "[图片]", fileId, context);
    }

    private Conversation lockConversationForSend(UUID id, UUID sender) {
        Conversation conversation = access.lockOwned(id, sender);
        UUID peer = conversation.peer(sender);
        access.requireEnabled(sender, peer);
        access.checkBlocks(sender, peer);
        return conversation;
    }

    private MessageView append(Conversation conversation, UUID sender, MessageType type, String content,
                               UUID fileId, MessageContext context) {
        UUID id = conversation.getId();
        UUID peer = conversation.peer(sender);
        long sequence = conversation.getLastSequence() + 1;
        Message message = new Message();
        message.setMessageSequence(sequence);
        message.setType(type);
        message.setContent(content);
        message.setFileId(fileId);
        message.setConversationId(id);
        message.setSenderId(sender);
        if (context != null) {
            message.setContextType(context.type());
            message.setContextId(context.id());
        }
        if (messages.insert(message) != 1 || conversations.setLatest(id, sequence) != 1) {
            throw new IllegalStateException("消息与会话预览保存失败");
        }
        boolean unread = conversations.hasUnread(id, sender);
        if (conversations.acknowledge(id, sender, sequence) != 1) {
            throw new IllegalStateException("发送者已读位置更新失败");
        }
        if (unread) {
            events.publishEvent(ChatDelivery.read(peer, id, sender, sequence));
        }
        MessageView view = MessageView.from(message, apiPaths);
        events.publishEvent(ChatDelivery.sent(peer, view));
        return view;
    }

    @Override
    public MessagePage listMessages(UUID userId, UUID id, Long beforeSequence, Long afterSequence, int size) {
        Conversation conversation = conversations.ownedForRead(id, userId);
        if (conversation == null) {
            throw new BusinessException(ErrorCode.CONVERSATION_NOT_FOUND);
        }
        List<Message> rows = afterSequence == null ? messages.before(id, beforeSequence, size + 1)
                : messages.after(id, afterSequence, size + 1);
        List<Message> page = new ArrayList<>(rows.subList(0, Math.min(size, rows.size())));
        if (afterSequence == null) {
            Collections.reverse(page);
        }
        acknowledge(userId, conversation);
        var items = page.stream().map(message -> MessageView.from(message, apiPaths)).toList();
        return new MessagePage(items, rows.size() > size);
    }

    @Override
    public FileContent readImage(UUID userId, UUID id, UUID messageId) {
        Message message = messages.selectOwnedById(messageId, userId);
        if (message == null || !id.equals(message.getConversationId()) || message.getFileId() == null) {
            throw new BusinessException(ErrorCode.CONVERSATION_NOT_FOUND);
        }
        return files.read(message.getFileId());
    }

    @Override
    public ConversationView markConversationRead(UUID userId, UUID id) {
        acknowledge(userId, access.lockOwned(id, userId));
        return getConversation(userId, id);
    }

    @Override
    public ReadAllConversationsView markAllConversationsRead(UUID userId) {
        int advanced = 0;
        for (Conversation row : conversations.unacknowledged(userId)) {
            advanced += acknowledge(userId, access.lockOwned(row.getId(), userId));
        }
        return new ReadAllConversationsView(advanced, conversations.unread(userId));
    }

    private int acknowledge(UUID userId, Conversation row) {
        if (row.getLastSequence() == 0) {
            return 0;
        }
        int changed = conversations.acknowledge(row.getId(), userId, row.getLastSequence());
        if (changed > 0) {
            events.publishEvent(ChatDelivery.read(row.peer(userId), row.getId(), userId, row.getLastSequence()));
        }
        return changed;
    }

    @Override
    public UnreadCountView getUnreadSummary(UUID userId) {
        return new UnreadCountView(conversations.unread(userId));
    }
}
