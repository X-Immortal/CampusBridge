package com.campusbridge.core.chat.service.impl;

import com.campusbridge.core.common.enums.ContentItemType;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.chat.dto.request.CreateConversationRequest;
import com.campusbridge.core.chat.dto.request.SendMessageRequest;
import com.campusbridge.core.chat.dto.view.ConversationView;
import com.campusbridge.core.chat.dto.view.ReadAllConversationsView;
import com.campusbridge.core.common.dto.view.UnreadCountView;
import com.campusbridge.core.chat.entity.Conversation;
import com.campusbridge.core.chat.entity.Message;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.chat.enums.ConversationType;
import com.campusbridge.core.chat.enums.MessageType;
import com.campusbridge.core.chat.mapper.ConversationMapper;
import com.campusbridge.core.chat.mapper.MessageMapper;
import com.campusbridge.core.chat.mapper.UserBlockMapper;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.chat.service.ConversationService;
import com.campusbridge.core.file.dto.FileContent;
import com.campusbridge.core.file.enums.FilePurpose;
import com.campusbridge.core.file.service.FileService;
import org.springframework.web.multipart.MultipartFile;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Transactional
@Service
@RequiredArgsConstructor
public class ConversationServiceImpl implements ConversationService {
    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;


    private final ConversationMapper conversationMapper;
    private final MessageMapper messageMapper;
    private final UserMapper userMapper;
    private final UserBlockMapper userBlockMapper;
    private final FileService fileService;

    @Override
    public Message sendMessage(Long senderId, Long conversationId, SendMessageRequest request) {
        return sendMessage(senderId, conversationId, request, List.of());
    }

    @Override
    public PagedResult<ConversationView> listConversations(
            Long ownerId,
            Integer page,
            Integer size) {
        requireUserId(ownerId);
        Page<ConversationView> result = conversationMapper.selectByOwnerId(toPage(page, size), ownerId);
        return new PagedResult<>(
                result.getRecords(), (int) result.getCurrent(), (int) result.getSize(), result.getTotal());
    }

    @Override
    public ConversationView createConversation(
            Long ownerId,
            CreateConversationRequest request) {
        requireUserId(ownerId);
        validateCreateConversationRequest(ownerId, request);
        requireCommunicationAllowed(ownerId, request.getPeerUserId());

        LocalDateTime now = LocalDateTime.now();
        ContentItemType relatedType = request.getRelatedType();
        // Create both owner views in a stable order when users open the same chat concurrently.
        Long firstId = Math.min(ownerId, request.getPeerUserId());
        Long secondId = Math.max(ownerId, request.getPeerUserId());
        Conversation first = ensureConversation(firstId, secondId, relatedType, request.getRelatedId(), now);
        Conversation second = ensureConversation(secondId, firstId, relatedType, request.getRelatedId(), now);
        Conversation conversation = ownerId.equals(firstId) ? first : second;
        Conversation peerConversation = ownerId.equals(firstId) ? second : first;

        if (shouldInsertInitialMessage(conversation, request.getInitialMessage())) {
            touchConversationPair(conversation, peerConversation, now);
            Message ownerMessage = buildMessage(
                    conversation.getId(),
                    ownerId,
                    MessageType.TEXT,
                    request.getInitialMessage(),
                    now,
                    now);
            Message peerMessage = buildMessage(
                    peerConversation.getId(),
                    ownerId,
                    MessageType.TEXT,
                    request.getInitialMessage(),
                    null,
                    now);
            insertMessage(ownerMessage);
            insertMessage(peerMessage);
        }
        return conversationMapper.selectOwnedViewById(conversation.getId(), ownerId);
    }

    @Override
    public PagedResult<Message> listMessages(
            Long ownerId,
            Long conversationId,
            Integer page,
            Integer size) {
        requireUserId(ownerId);
        Conversation conversation = requireOwnedConversation(ownerId, conversationId);
        LocalDateTime readAt = LocalDateTime.now();
        messageMapper.markUnreadAsRead(conversation.getId(), readAt);

        Page<Message> result = messageMapper.selectPage(toPage(page, size),
                Wrappers.<Message>lambdaQuery().eq(Message::getConversationId, conversation.getId())
                        .orderByDesc(Message::getCreatedAt, Message::getId));
        return new PagedResult<>(
                result.getRecords().stream().map(this::withImageUrl).toList(),
                (int) result.getCurrent(), (int) result.getSize(), result.getTotal());
    }

    @Override
    public Message sendMessage(
            Long senderId,
            Long conversationId,
            SendMessageRequest request, List<MultipartFile> files) {
        requireUserId(senderId);
        validateMessage(request, files);

        Conversation conversation = requireOwnedConversation(senderId, conversationId);
        if (!Integer.valueOf(1).equals(conversation.getReplyable())) {
            throw new BusinessException(ErrorCode.CONV_002_NOT_REPLYABLE);
        }
        requireExistingEnabledUser(conversation.getPeerUserId());
        requireCommunicationAllowed(senderId, conversation.getPeerUserId());

        LocalDateTime now = LocalDateTime.now();
        Conversation peerConversation = ensureConversation(
                conversation.getPeerUserId(),
                senderId,
                conversation.getRelatedType(),
                conversation.getRelatedId(),
                now);
        touchConversationPair(conversation, peerConversation, now);
        Long fileId = request.getType() == MessageType.IMAGE
                ? fileService.save(senderId, FilePurpose.MESSAGE, files.get(0)).getId() : null;
        Message message = buildMessage(
                conversation.getId(),
                senderId,
                request.getType(),
                fileId == null ? request.getContent() : "[图片]",
                now,
                now);
        message.setFileId(fileId);
        insertMessage(message);

        Message peerMessage = buildMessage(
                peerConversation.getId(),
                senderId,
                request.getType(),
                fileId == null ? request.getContent() : "[图片]",
                null,
                now);
        peerMessage.setFileId(fileId);
        insertMessage(peerMessage);

        return withImageUrl(message);
    }

    @Override
    public ConversationView markConversationRead(
            Long ownerId,
            Long conversationId) {
        requireUserId(ownerId);
        Conversation conversation = requireOwnedConversation(ownerId, conversationId);
        messageMapper.markUnreadAsRead(conversation.getId(), LocalDateTime.now());
        return conversationMapper.selectOwnedViewById(conversation.getId(), ownerId);
    }

    @Override
    public ReadAllConversationsView markAllConversationsRead(Long ownerId) {
        requireUserId(ownerId);
        int updatedCount = messageMapper.markOwnerUnreadAsRead(ownerId, LocalDateTime.now());
        return new ReadAllConversationsView(updatedCount, messageMapper.countOwnerUnread(ownerId));
    }

    @Override
    public UnreadCountView getUnreadSummary(Long ownerId) {
        requireUserId(ownerId);
        return new UnreadCountView(messageMapper.countOwnerUnread(ownerId));
    }

    private void validateCreateConversationRequest(
            Long ownerId,
            CreateConversationRequest request) {
        requireExistingEnabledUser(request.getPeerUserId());
        if (ownerId.equals(request.getPeerUserId())) {
            throwValidation("peerUserId must not be current user");
        }
    }

    private void validateMessage(SendMessageRequest request, List<MultipartFile> files) {
        if (request.getType() == null) {
            throwValidation("type is required");
        }
        if (request.getType() == MessageType.TEXT) {
            if (!files.isEmpty() || isBlank(request.getContent()) || request.getContent().length() > 2000) {
                throwValidation("文本消息需要非空正文且不能携带图片");
            }
        } else if (files.size() != 1) {
            throwValidation("图片消息必须提交一张图片");
        }
    }

    private Message withImageUrl(Message message) {
        if (message.getType() == MessageType.IMAGE) {
            message.setContent("/api/v1/conversations/" + message.getConversationId()
                    + "/messages/" + message.getId() + "/image");
        }
        return message;
    }

    @Override
    public FileContent readImage(Long ownerId, Long conversationId, Long messageId) {
        requireUserId(ownerId);
        requireOwnedConversation(ownerId, conversationId);
        Message message = messageMapper.selectById(messageId);
        if (message == null || !conversationId.equals(message.getConversationId())
                || message.getType() != MessageType.IMAGE || message.getFileId() == null) {
            throw new BusinessException(ErrorCode.CONV_001_NOT_FOUND);
        }
        return fileService.read(message.getFileId());
    }

    private Conversation requireOwnedConversation(Long ownerId, Long conversationId) {
        if (conversationId == null) {
            throwValidation("conversationId is required");
        }
        Conversation conversation = conversationMapper.selectOwnedById(conversationId, ownerId);
        if (conversation == null) {
            throw new BusinessException(ErrorCode.CONV_001_NOT_FOUND);
        }
        return conversation;
    }

    private void requireCommunicationAllowed(Long firstUserId, Long secondUserId) {
        if (userBlockMapper.existsEitherDirection(firstUserId, secondUserId)) {
            throw new BusinessException(ErrorCode.CONV_003_BLOCKED);
        }
    }

    private Message buildMessage(
            Long conversationId,
            Long senderId,
            MessageType type,
            String content,
            LocalDateTime readAt,
            LocalDateTime createdAt) {
        Message message = new Message();
        message.setConversationId(conversationId);
        message.setSenderId(senderId);
        message.setType(type);
        message.setContent(content);
        message.setReadAt(readAt);
        message.setCreatedAt(createdAt);
        return message;
    }

    private void insertMessage(Message message) {
        int affectedRows = messageMapper.insert(message);
        if (affectedRows != 1) {
            throw new BusinessException(
                    ErrorCode.COMMON_999_INTERNAL_ERROR,
                    "Failed to create message");
        }
    }

    private String buildConversationTitle(ContentItemType relatedType, Long relatedId) {
        return relatedType + " conversation #" + relatedId;
    }

    private Conversation ensureConversation(
            Long ownerId,
            Long peerUserId,
            ContentItemType relatedType,
            Long relatedId,
            LocalDateTime now) {
        Conversation conversation = conversationMapper.selectPrivateByOwnerAndPeer(
                ownerId,
                peerUserId);
        if (conversation != null) {
            return conversation;
        }

        Conversation created = new Conversation();
        created.setType(ConversationType.PRIVATE);
        created.setTitle(buildConversationTitle(relatedType, relatedId));
        created.setOwnerId(ownerId);
        created.setPeerUserId(peerUserId);
        created.setRelatedType(relatedType);
        created.setRelatedId(relatedId);
        created.setReplyable(1);
        created.setLastMessageAt(now);
        created.setCreatedAt(now);

        try {
            if (conversationMapper.insert(created) != 1) {
                throw new BusinessException(ErrorCode.COMMON_999_INTERNAL_ERROR, "Failed to create conversation");
            }
            return created;
        } catch (DuplicateKeyException ex) {
            Conversation existing = conversationMapper.selectPrivateByOwnerAndPeerCurrent(ownerId, peerUserId);
            if (existing == null) {
                throw ex;
            }
            return existing;
        }
    }

    private boolean shouldInsertInitialMessage(
            Conversation conversation,
            String initialMessage) {
        if (conversation == null || isBlank(initialMessage)) {
            return false;
        }
        return messageMapper.countByConversationTypeAndContent(
                conversation.getId(),
                MessageType.TEXT,
                initialMessage) == 0;
    }

    private void touchConversationPair(
            Conversation owner, Conversation peer, LocalDateTime messageAt) {
        // Both send directions lock the same parent rows before inserting message copies.
        Conversation first = owner.getId() < peer.getId() ? owner : peer;
        Conversation second = owner.getId() < peer.getId() ? peer : owner;
        touchConversation(first, second.getOwnerId(), messageAt);
        touchConversation(second, first.getOwnerId(), messageAt);
    }

    private void touchConversation(
            Conversation conversation,
            Long peerUserId,
            LocalDateTime lastMessageAt) {
        if (conversationMapper.updateLastMessageAt(conversation.getId(), peerUserId, lastMessageAt) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "Conversation changed before sending");
        }
        conversation.setPeerUserId(peerUserId);
        conversation.setLastMessageAt(lastMessageAt);
    }

    private <T> Page<T> toPage(Integer page, Integer size) {
        int normalizedPage = page == null || page < 1 ? DEFAULT_PAGE : page;
        int normalizedSize = size == null || size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        return new Page<>(normalizedPage, normalizedSize);
    }

    private void requireUserId(Long userId) {
        if (userId == null) {
            throw new BusinessException(ErrorCode.AUTH_001_UNAUTHORIZED);
        }
    }

    private void throwValidation(String message) {
        throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR, message);
    }

    private void requireExistingEnabledUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_001_NOT_FOUND);
        }
        if (Integer.valueOf(0).equals(user.getEnabled())) {
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR, "peer user disabled");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
