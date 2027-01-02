package com.campusbridge.chat;

import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.chat.entity.Conversation;
import com.campusbridge.chat.mapper.ConversationMapper;
import com.campusbridge.chat.mapper.UserBlockMapper;
import com.campusbridge.chat.service.ChatAccess;
import com.campusbridge.chat.service.impl.ChatAccessImpl;
import com.campusbridge.common.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.TestIds.uid;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class BlockServiceTest {
    private final ConversationMapper conversations = mock(ConversationMapper.class);
    private final AccountReadService accounts = mock(AccountReadService.class);
    private final ChatAccess access = new ChatAccessImpl(conversations, mock(UserBlockMapper.class), accounts);

    @Test
    void bothDirectionsUseTheSameConversationPairLock() {
        when(accounts.enabled(uid(1))).thenReturn(true);
        when(accounts.enabled(uid(2))).thenReturn(true);
        when(conversations.lockPair(uid(1), uid(2))).thenReturn(new Conversation());

        access.lockPair(uid(2), uid(1));
        access.lockPair(uid(1), uid(2));

        InOrder locks = inOrder(conversations);
        locks.verify(conversations).ensurePair(any(), eq(uid(1)), eq(uid(2)));
        locks.verify(conversations).lockPair(uid(1), uid(2));
        locks.verify(conversations).ensurePair(any(), eq(uid(1)), eq(uid(2)));
        locks.verify(conversations).lockPair(uid(1), uid(2));
    }

    @Test
    void cannotOpenAConversationWithSelfOrDisabledUser() {
        assertRejected(ErrorCode.INVALID_REQUEST, () -> access.lockPair(uid(1), uid(1)));
        verifyNoInteractions(conversations);
        when(accounts.enabled(uid(1))).thenReturn(true);
        when(accounts.enabled(uid(2))).thenReturn(false);
        assertRejected(ErrorCode.USER_NOT_FOUND, () -> access.lockPair(uid(1), uid(2)));
        verifyNoInteractions(conversations);
    }
}
