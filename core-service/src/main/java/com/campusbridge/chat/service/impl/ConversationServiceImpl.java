package com.campusbridge.chat.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.chat.dto.MessageInput;
import com.campusbridge.chat.dto.MessagePart;
import com.campusbridge.chat.dto.request.CreateConversationRequest;
import com.campusbridge.chat.dto.request.SendMessageRequest;
import com.campusbridge.chat.dto.view.ConversationView;
import com.campusbridge.chat.dto.view.MessagePage;
import com.campusbridge.chat.dto.view.MessageView;
import com.campusbridge.chat.dto.view.ReadAllConversationsView;
import com.campusbridge.chat.entity.Conversation;
import com.campusbridge.chat.entity.Message;
import com.campusbridge.chat.event.ChatDelivery;
import com.campusbridge.chat.mapper.ConversationMapper;
import com.campusbridge.chat.mapper.MessageMapper;
import com.campusbridge.chat.service.ChatAccess;
import com.campusbridge.chat.service.ConversationService;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.error.FieldValidationException;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.common.web.UnreadCountView;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.service.FileService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;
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
    public PagedResult<ConversationView> listConversations(Long userId, int page, int size) {
        var result = conversations.list(new Page<>(page, size), userId);
        return new PagedResult<>(result.getRecords().stream().map(row -> row.toView(apiPaths)).toList(),
                page, size, result.getTotal());
    }

    @Override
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
        if (request.initialMessage() != null) {
            append(id, userId, peer, request.initialMessage(), List.of());
        }
        return getConversation(userId, id);
    }

    @Override
    public MessageView sendMessage(Long sender, Long id, SendMessageRequest request, List<MultipartFile> uploads) {
        long peer = lockConversationForSend(id, sender);
        return append(id, sender, peer, request.content(), uploads);
    }

    private long lockConversationForSend(long id, long sender) {
        long peer = access.lockOwned(id, sender).peer(sender);
        access.requireEnabled(sender, peer);
        access.checkBlocks(sender, peer);
        return peer;
    }

    private MessageView append(long id, long sender, long peer, List<MessageInput> input, List<MultipartFile> uploads) {
        int length = 0;
        var used = new HashSet<Integer>();
        for (MessageInput part : input) {
            if (part instanceof MessageInput.Upload image) {
                int index = image.index();
                if (index < 0 || index >= uploads.size() || !used.add(index)) {
                    throw new FieldValidationException("content", "图片下标超出范围或重复");
                }
            } else {
                length += part instanceof MessagePart.Text text ? text.text().length() : 1;
            }
        }
        if (used.size() != uploads.size()) {
            throw new FieldValidationException("files", "上传图片必须与消息中的图片一一对应");
        }
        if (length > 2000) {
            throw new FieldValidationException("content", "消息最多 2000 字，每个引用计一字");
        }
        List<MessagePart> content = new ArrayList<>();
        for (MessageInput part : input) {
            if (part instanceof MessageInput.Upload image) {
                long fileId = files.save(sender, FilePurpose.MESSAGE, uploads.get(image.index())).getId();
                content.add(new MessagePart.Image(fileId, null));
            } else if (part instanceof MessagePart.Inline inline) {
                content.add(inline);
            }
        }
        String preview = content.stream().map(MessagePart::preview).collect(Collectors.joining());
        if (preview.isBlank()) {
            throw new FieldValidationException("content", "消息不能为空");
        }
        Message message = new Message();
        message.setContent(content);
        message.setConversationId(id);
        message.setSenderId(sender);
        message.setPreview(preview);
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
    public FileContent readImage(Long userId, Long id, Long messageId, Long fileId) {
        Message message = messages.selectOwnedById(messageId, userId);
        if (message == null || !id.equals(message.getConversationId())
                || message.getContent().stream().noneMatch(part -> part instanceof MessagePart.Image image
                        && fileId.equals(image.fileId()))) {
            throw new BusinessException(ErrorCode.CONVERSATION_NOT_FOUND);
        }
        return files.read(fileId);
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
