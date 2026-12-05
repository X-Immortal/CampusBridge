package com.campusbridge.core.chat;

import com.campusbridge.core.account.service.AccountReadService;
import com.campusbridge.core.chat.entity.Conversation;
import com.campusbridge.core.chat.mapper.ConversationMapper;
import com.campusbridge.core.chat.mapper.UserBlockMapper;
import com.campusbridge.core.chat.service.ChatAccess;
import com.campusbridge.core.chat.service.impl.ChatAccessImpl;
import com.campusbridge.core.common.BusinessException;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
        when(accounts.enabled(1L)).thenReturn(true);
        when(accounts.enabled(2L)).thenReturn(true);
        when(conversations.lockPair(1L, 2L)).thenReturn(new Conversation());

        access.lockPair(2, 1);
        access.lockPair(1, 2);

        InOrder locks = inOrder(conversations);
        locks.verify(conversations).ensurePair(1, 2);
        locks.verify(conversations).lockPair(1, 2);
        locks.verify(conversations).ensurePair(1, 2);
        locks.verify(conversations).lockPair(1, 2);
    }

    @Test
    void cannotOpenAConversationWithSelfOrDisabledUser() {
        assertThatThrownBy(() -> access.lockPair(1, 1)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(conversations);
        when(accounts.enabled(1)).thenReturn(true);
        when(accounts.enabled(2)).thenReturn(false);
        assertThatThrownBy(() -> access.lockPair(1, 2)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(conversations);
    }
}
