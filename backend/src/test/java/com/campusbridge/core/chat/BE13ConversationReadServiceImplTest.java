package com.campusbridge.core.chat;

import com.campusbridge.core.common.enums.ContentItemType;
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
import com.campusbridge.core.chat.service.impl.ConversationServiceImpl;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.file.enums.FilePurpose;
import com.campusbridge.core.file.entity.StoredFile;
import org.springframework.mock.web.MockMultipartFile;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BE13ConversationReadServiceImplTest {
    private static final Long OWNER_ID = 1L;
    private static final Long CONVERSATION_ID = 10L;

    @Mock
    private ConversationMapper conversationMapper;

    @Mock
    private MessageMapper messageMapper;

    @Mock
    private UserMapper userMapper;

    @Mock
    private UserBlockMapper userBlockMapper;

    @Mock
    private FileService fileService;

    private ConversationServiceImpl conversationService;

    @BeforeEach
    void setUp() {
        conversationService = new ConversationServiceImpl(
                conversationMapper,
                messageMapper,
                userMapper,
                userBlockMapper,
                fileService);
    }

    @Test
    void listMessagesMarksOwnedConversationUnreadMessagesRead() {
        when(conversationMapper.selectOwnedById(CONVERSATION_ID, OWNER_ID))
                .thenReturn(conversation());
        when(messageMapper.selectPage(any(Page.class), any())).thenAnswer(invocation -> {
            Page<Message> result = invocation.getArgument(0);
            result.setRecords(List.of(message()));
            result.setTotal(1);
            return result;
        });

        PagedResult<Message> result = conversationService.listMessages(
                OWNER_ID,
                CONVERSATION_ID,
                1,
                20);

        assertThat(result.getItems()).hasSize(1);
        verify(messageMapper).markUnreadAsRead(eq(CONVERSATION_ID), any(LocalDateTime.class));
    }

    @Test
    void markConversationReadUpdatesUnreadMessagesAndReturnsFreshConversation() {
        when(conversationMapper.selectOwnedById(CONVERSATION_ID, OWNER_ID))
                .thenReturn(conversation());
        ConversationView view = conversationView();
        view.setUnreadCount(0);
        when(conversationMapper.selectOwnedViewById(CONVERSATION_ID, OWNER_ID)).thenReturn(view);

        ConversationView updated = conversationService.markConversationRead(OWNER_ID, CONVERSATION_ID);

        assertThat(updated.getUnreadCount()).isZero();
        verify(messageMapper).markUnreadAsRead(eq(CONVERSATION_ID), any(LocalDateTime.class));
    }

    @Test
    void markAllConversationsReadReturnsUpdatedUnreadCount() {
        when(messageMapper.markOwnerUnreadAsRead(eq(OWNER_ID), any(LocalDateTime.class))).thenReturn(5);
        when(messageMapper.countOwnerUnread(OWNER_ID)).thenReturn(0L);

        ReadAllConversationsView result = conversationService.markAllConversationsRead(OWNER_ID);

        assertThat(result.updatedCount()).isEqualTo(5);
        assertThat(result.unreadCount()).isZero();
    }

    @Test
    void getUnreadSummaryReturnsOwnerUnreadCount() {
        when(messageMapper.countOwnerUnread(OWNER_ID)).thenReturn(4L);

        UnreadCountView result = conversationService.getUnreadSummary(OWNER_ID);

        assertThat(result.unreadCount()).isEqualTo(4L);
    }

    @Test
    void markConversationReadRejectsConversationNotOwnedByCurrentUser() {
        when(conversationMapper.selectOwnedById(CONVERSATION_ID, OWNER_ID)).thenReturn(null);

        assertThatThrownBy(() -> conversationService.markConversationRead(OWNER_ID, CONVERSATION_ID))
                .isInstanceOfSatisfying(BusinessException.class, ex ->
                        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONV_001_NOT_FOUND));
    }

    @Test
    void sendMessageRejectsConversationWhenEitherUserHasBlockedTheOther() {
        when(userMapper.selectById(2L)).thenReturn(enabledPeer());
        when(conversationMapper.selectOwnedById(CONVERSATION_ID, OWNER_ID))
                .thenReturn(conversation());
        when(userBlockMapper.existsEitherDirection(OWNER_ID, 2L)).thenReturn(true);

        SendMessageRequest request = new SendMessageRequest();
        request.setType(MessageType.TEXT);
        request.setContent("hello");

        assertThatThrownBy(() -> conversationService.sendMessage(OWNER_ID, CONVERSATION_ID, request))
                .isInstanceOfSatisfying(BusinessException.class, ex ->
                        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONV_003_BLOCKED));
    }

    @Test
    void imageMessageCopiesShareFileAndReturnOwnersReadUrl() {
        when(userMapper.selectById(2L)).thenReturn(enabledPeer());
        Conversation peer = conversation();
        peer.setId(11L);
        peer.setOwnerId(2L);
        peer.setPeerUserId(OWNER_ID);
        StoredFile stored = org.mockito.Mockito.mock(StoredFile.class);
        when(stored.getId()).thenReturn(30L);
        MockMultipartFile image = new MockMultipartFile("files", "chat.png", "image/png", new byte[]{1});
        when(conversationMapper.selectOwnedById(CONVERSATION_ID, OWNER_ID)).thenReturn(conversation());
        when(conversationMapper.selectPrivateByOwnerAndPeer(2L, OWNER_ID)).thenReturn(peer);
        when(fileService.save(OWNER_ID, FilePurpose.MESSAGE, image)).thenReturn(stored);
        when(conversationMapper.updateLastMessageAt(any(), any(), any())).thenReturn(1);
        when(messageMapper.insert(any(Message.class))).thenAnswer(invocation -> {
            Message inserted = invocation.getArgument(0);
            inserted.setId(inserted.getConversationId().equals(CONVERSATION_ID) ? 100L : 101L);
            return 1;
        });
        SendMessageRequest request = new SendMessageRequest();
        request.setType(MessageType.IMAGE);
        Message response = conversationService.sendMessage(OWNER_ID, CONVERSATION_ID, request, List.of(image));
        ArgumentCaptor<Message> copies = ArgumentCaptor.forClass(Message.class);
        verify(messageMapper, org.mockito.Mockito.times(2)).insert(copies.capture());
        assertThat(copies.getAllValues()).extracting(Message::getFileId).containsExactly(30L, 30L);
        assertThat(response.getContent()).isEqualTo("/api/v1/conversations/10/messages/100/image");
    }

    @Test
    void imageReadRejectsMessageFromAnotherConversation() {
        when(conversationMapper.selectOwnedById(CONVERSATION_ID, OWNER_ID)).thenReturn(conversation());
        Message other = message();
        other.setConversationId(11L);
        other.setType(MessageType.IMAGE);
        other.setFileId(30L);
        when(messageMapper.selectById(100L)).thenReturn(other);
        assertThatThrownBy(() -> conversationService.readImage(OWNER_ID, CONVERSATION_ID, 100L))
                .isInstanceOf(BusinessException.class);
        org.mockito.Mockito.verifyNoInteractions(fileService);
    }

    @Test
    void textCannotCarryFilesAndImageRequiresExactlyOne() {
        MockMultipartFile image = new MockMultipartFile("files", "chat.png", "image/png", new byte[]{1});
        SendMessageRequest request = new SendMessageRequest(MessageType.TEXT, "hello");
        assertThatThrownBy(() -> conversationService.sendMessage(OWNER_ID, CONVERSATION_ID, request, List.of(image)))
                .isInstanceOf(BusinessException.class);
        request.setType(MessageType.IMAGE);
        assertThatThrownBy(() -> conversationService.sendMessage(OWNER_ID, CONVERSATION_ID, request))
                .isInstanceOf(BusinessException.class);
        org.mockito.Mockito.verifyNoInteractions(fileService);
    }

    @Test
    void createConversationReusesTheSamePrivateConversationAcrossDifferentContexts() {
        Conversation ownerConversation = conversation();
        Conversation peerConversation = conversation();
        peerConversation.setId(11L);
        peerConversation.setOwnerId(2L);
        peerConversation.setPeerUserId(OWNER_ID);

        User peerUser = new User();
        peerUser.setId(2L);
        peerUser.setEnabled(1);
        when(userMapper.selectById(2L)).thenReturn(peerUser);
        when(conversationMapper.selectPrivateByOwnerAndPeer(OWNER_ID, 2L))
                .thenReturn(ownerConversation);
        when(conversationMapper.selectPrivateByOwnerAndPeer(2L, OWNER_ID))
                .thenReturn(peerConversation);

        CreateConversationRequest request = new CreateConversationRequest();
        request.setPeerUserId(2L);
        request.setRelatedType(ContentItemType.POST);
        request.setRelatedId(99L);

        when(conversationMapper.selectOwnedViewById(CONVERSATION_ID, OWNER_ID))
                .thenReturn(conversationView());
        ConversationView result = conversationService.createConversation(OWNER_ID, request);

        assertThat(result.getId()).isEqualTo(CONVERSATION_ID);
        assertThat(result.getRelatedType()).isEqualTo(ContentItemType.TASK);
        verify(conversationMapper).selectPrivateByOwnerAndPeer(OWNER_ID, 2L);
        verify(conversationMapper).selectPrivateByOwnerAndPeer(2L, OWNER_ID);
    }

    private User enabledPeer() {
        User user = new User();
        user.setId(2L);
        user.setEnabled(1);
        return user;
    }

    @Test
    void sendingToDisabledPeerIsRejected() {
        User peer = enabledPeer();
        peer.setEnabled(0);
        when(userMapper.selectById(2L)).thenReturn(peer);
        when(conversationMapper.selectOwnedById(CONVERSATION_ID, OWNER_ID)).thenReturn(conversation());
        SendMessageRequest request = new SendMessageRequest();
        request.setType(MessageType.TEXT);
        request.setContent("Hello");
        assertThatThrownBy(() -> conversationService.sendMessage(OWNER_ID, CONVERSATION_ID, request))
                .isInstanceOf(BusinessException.class);
    }

    private Conversation conversation() {
        Conversation conversation = new Conversation();
        conversation.setId(CONVERSATION_ID);
        conversation.setOwnerId(OWNER_ID);
        conversation.setPeerUserId(2L);
        conversation.setType(ConversationType.PRIVATE);
        conversation.setRelatedType(ContentItemType.TASK);
        conversation.setRelatedId(20L);
        conversation.setReplyable(1);
        return conversation;
    }

    private ConversationView conversationView() {
        ConversationView view = new ConversationView();
        view.setId(CONVERSATION_ID);
        view.setOwnerId(OWNER_ID);
        view.setPeerUserId(2L);
        view.setType(ConversationType.PRIVATE);
        view.setRelatedType(ContentItemType.TASK);
        view.setRelatedId(20L);
        view.setReplyable(1);
        return view;
    }

    private Message message() {
        Message message = new Message();
        message.setId(100L);
        message.setConversationId(CONVERSATION_ID);
        message.setSenderId(2L);
        message.setType(MessageType.TEXT);
        message.setContent("我已到达取件点。");
        message.setCreatedAt(LocalDateTime.now());
        return message;
    }
}
