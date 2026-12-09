package com.campusbridge.core.chat.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.chat.dto.request.CreateConversationRequest;
import com.campusbridge.core.chat.dto.request.MessageContext;
import com.campusbridge.core.chat.dto.request.SendMessageRequest;
import com.campusbridge.core.chat.dto.view.ConversationView;
import com.campusbridge.core.chat.dto.view.MessagePage;
import com.campusbridge.core.chat.dto.view.MessageView;
import com.campusbridge.core.chat.dto.view.ReadAllConversationsView;
import com.campusbridge.core.chat.entity.Conversation;
import com.campusbridge.core.chat.entity.Message;
import com.campusbridge.core.chat.enums.MessageType;
import com.campusbridge.core.chat.event.ChatDelivery;
import com.campusbridge.core.chat.mapper.ConversationMapper;
import com.campusbridge.core.chat.mapper.MessageMapper;
import com.campusbridge.core.chat.service.ChatAccess;
import com.campusbridge.core.chat.service.ConversationService;
import com.campusbridge.core.common.ApiPaths;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.dto.view.UnreadCountView;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.file.dto.view.FileContent;
import com.campusbridge.core.file.enums.FilePurpose;
import com.campusbridge.core.file.service.FileService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
    public PagedResult<ConversationView> listConversations(Long userId, int page, int size) {
        var result = conversations.list(new Page<>(page, size), userId);
        return new PagedResult<>(result.getRecords().stream().map(row -> row.toView(apiPaths)).toList(),
                page, size, result.getTotal());
    }

    @Override
    @Transactional(readOnly = true)
    public ConversationView getConversation(long userId, long id) {
        var row = conversations.view(id, userId);
        if (row == null) {
            throw new BusinessException(ErrorCode.CONVERSATION_NOT_FOUND);
        }
        return row.toView(apiPaths);
    }

    @Override
    public ConversationView createConversation(Long userId, CreateConversationRequest request) {
        long peer = request.peerUserId();
        var conversation = access.lockPair(userId, peer);
        access.checkBlocks(userId, peer);
        long id = conversation.getId();
        if (!conversations.hasParticipant(id, userId)) {
            if (conversations.addParticipants(id, conversation.getUserAId(), conversation.getUserBId()) != 2) {
                throw new IllegalStateException("私聊会话参与者创建失败");
            }
            conversations.activate(id);
        }
        if (request.initialMessage() != null || request.context() != null) {
            String content = request.initialMessage();
            if (content == null) {
                content = request.context().type() == ContentItemType.POST ? "来自帖子" : "来自任务";
            }
            append(id, userId, peer, MessageType.TEXT, content, null, request.context());
        }
        return getConversation(userId, id);
    }

    @Override
    public MessageView sendMessage(Long sender, Long id, SendMessageRequest request) {
        long peer = lockConversationForSend(id, sender);
        return append(id, sender, peer, MessageType.TEXT, request.content().strip(), null, request.context());
    }

    @Override
    public MessageView sendImageMessage(Long sender, Long id, MultipartFile upload, MessageContext context) {
        long peer = lockConversationForSend(id, sender);
        long fileId = files.save(sender, FilePurpose.MESSAGE, upload).getId();
        return append(id, sender, peer, MessageType.IMAGE, "[图片]", fileId, context);
    }

    private long lockConversationForSend(long id, long sender) {
        long peer = access.lockOwned(id, sender).peer(sender);
        access.requireEnabled(sender, peer);
        access.checkBlocks(sender, peer);
        return peer;
    }

    private MessageView append(long id, long sender, long peer, MessageType type, String content,
                               Long fileId, MessageContext context) {
        Message message = new Message();
        message.setType(type);
        message.setContent(content);
        message.setFileId(fileId);
        message.setConversationId(id);
        message.setSenderId(sender);
        if (context != null) {
            message.setContextType(context.type());
            message.setContextId(context.id());
        }
        if (messages.insert(message) != 1 || conversations.setLatest(id, message.getId()) != 1) {
            throw new IllegalStateException("消息与会话预览保存失败");
        }
        boolean unread = conversations.hasUnread(id, sender);
        if (conversations.acknowledge(id, sender, message.getId()) != 1) {
            throw new IllegalStateException("发送者已读位置更新失败");
        }
        if (unread) {
            events.publishEvent(ChatDelivery.read(peer, id, sender, message.getId()));
        }
        MessageView view = MessageView.from(message, apiPaths);
        events.publishEvent(ChatDelivery.sent(peer, view));
        return view;
    }

    @Override
    public MessagePage listMessages(Long userId, long id, Long beforeId, Long afterId, int size) {
        Conversation conversation = conversations.ownedForRead(id, userId);
        if (conversation == null) {
            throw new BusinessException(ErrorCode.CONVERSATION_NOT_FOUND);
        }
        List<Message> rows = afterId == null ? messages.before(id, beforeId, size + 1)
                : messages.after(id, afterId, size + 1);
        List<Message> page = new ArrayList<>(rows.subList(0, Math.min(size, rows.size())));
        if (afterId == null) {
            Collections.reverse(page);
        }
        acknowledge(userId, conversation);
        var items = page.stream().map(message -> MessageView.from(message, apiPaths)).toList();
        return new MessagePage(items, rows.size() > size);
    }

    @Override
    public FileContent readImage(Long userId, Long id, Long messageId) {
        Message message = messages.selectOwnedById(messageId, userId);
        if (message == null || !id.equals(message.getConversationId()) || message.getFileId() == null) {
            throw new BusinessException(ErrorCode.CONVERSATION_NOT_FOUND);
        }
        return files.read(message.getFileId());
    }

    @Override
    public ConversationView markConversationRead(Long userId, Long id) {
        acknowledge(userId, access.lockOwned(id, userId));
        return getConversation(userId, id);
    }

    @Override
    public ReadAllConversationsView markAllConversationsRead(Long userId) {
        int advanced = 0;
        for (Conversation row : conversations.unacknowledged(userId)) {
            advanced += acknowledge(userId, access.lockOwned(row.getId(), userId));
        }
        return new ReadAllConversationsView(advanced, conversations.unread(userId));
    }

    private int acknowledge(long userId, Conversation row) {
        if (row.getLastMessageId() == null) {
            return 0;
        }
        int changed = conversations.acknowledge(row.getId(), userId, row.getLastMessageId());
        if (changed > 0) {
            events.publishEvent(ChatDelivery.read(row.peer(userId), row.getId(), userId, row.getLastMessageId()));
        }
        return changed;
    }

    @Override
    public UnreadCountView getUnreadSummary(Long userId) {
        return new UnreadCountView(conversations.unread(userId));
    }
}
