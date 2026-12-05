package com.campusbridge.core.chat.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.chat.dto.request.CreateConversationRequest;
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
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.dto.view.UnreadCountView;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.file.dto.FileContent;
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

    @Override
    public PagedResult<ConversationView> listConversations(Long userId, Integer page, Integer size) {
        if (page < 1 || size < 1 || size > 100) {
            throw invalid("分页参数无效");
        }
        var result = conversations.list(new Page<>(page, size), userId);
        return new PagedResult<>(result.getRecords(), page, size, result.getTotal());
    }

    @Override
    public ConversationView createConversation(Long userId, CreateConversationRequest request) {
        long peer = request.peerUserId();
        checkContext(request.contextType(), request.contextId());
        var conversation = access.lockPair(userId, peer);
        access.checkBlocks(userId, peer);
        long id = conversation.getId();
        if (!conversations.hasParticipant(id, userId)) {
            if (conversations.addParticipants(id, conversation.getUserAId(), conversation.getUserBId()) != 2) {
                throw new IllegalStateException("私聊会话参与者创建失败");
            }
            conversations.activate(id);
        }
        if (request.initialMessage() != null || request.contextId() != null) {
            String content = request.initialMessage();
            if (content == null) {
                content = request.contextType() == ContentItemType.POST ? "来自帖子" : "来自任务";
            }
            append(id, userId, peer,
                    new SendMessageRequest(MessageType.TEXT, content, request.contextType(), request.contextId()),
                    List.of());
        }
        return conversations.view(id, userId);
    }

    @Override
    public MessageView sendMessage(Long sender, Long id, SendMessageRequest request, List<MultipartFile> uploads) {
        Conversation row = access.lockOwned(id, sender);
        long peer = row.peer(sender);
        access.requireEnabled(sender, peer);
        access.checkBlocks(sender, peer);
        return append(id, sender, peer, request, uploads);
    }

    private MessageView append(long id, long sender, long peer, SendMessageRequest request,
                               List<MultipartFile> uploads) {
        checkContext(request.contextType(), request.contextId());
        if (request.type() == null || uploads.size() != request.type().getAttachmentCount()) {
            throw invalid("消息类型与附件数量不匹配");
        }
        Message message = new Message();
        if (request.type() == MessageType.TEXT) {
            if (request.content() == null || request.content().isBlank() || request.content().length() > 2000) {
                throw invalid("文本消息需填写 1 至 2000 字正文");
            }
            message.setContent(request.content().strip());
        } else {
            if (request.content() != null && !request.content().isBlank()) {
                throw invalid("图片消息仅支持一张图片");
            }
            message.setFileId(files.save(sender, FilePurpose.MESSAGE, uploads.get(0)).getId());
            message.setContent("[图片]");
        }
        message.setType(request.type());
        message.setConversationId(id);
        message.setSenderId(sender);
        message.setContextType(request.contextType());
        message.setContextId(request.contextId());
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
        MessageView view = MessageView.from(message);
        events.publishEvent(ChatDelivery.sent(peer, view));
        return view;
    }

    @Override
    public MessagePage listMessages(Long userId, long id, Long beforeId, Long afterId, int size) {
        if ((beforeId != null && afterId != null) || (beforeId != null && beforeId < 1)
                || (afterId != null && afterId < 0) || size < 1 || size > 100) {
            throw invalid("消息游标或条数无效");
        }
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
        return new MessagePage(page.stream().map(MessageView::from).toList(), rows.size() > size);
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
        return conversations.view(id, userId);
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

    private void checkContext(ContentItemType type, Long id) {
        if ((type == null) != (id == null) || (id != null && id < 1)) {
            throw invalid("来源类型与编号必须成对提供");
        }
    }

    private BusinessException invalid(String message) {
        return new BusinessException(ErrorCode.INVALID_REQUEST, message);
    }
}
