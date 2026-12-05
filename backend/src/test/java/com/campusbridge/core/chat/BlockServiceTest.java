package com.campusbridge.core.chat;

import com.campusbridge.core.chat.mapper.ConversationMapper;
import com.campusbridge.core.chat.mapper.UserBlockMapper;
import com.campusbridge.core.chat.service.ChatAccess;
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
    private final ChatAccess access = new ChatAccess(conversations, mock(UserBlockMapper.class));

    @Test
    void bothDirectionsUseTheSameUserLockOrder() {
        when(conversations.lockUser(1L)).thenReturn(true);
        when(conversations.lockUser(2L)).thenReturn(true);
        access.lockPair(2, 1);
        InOrder locks = inOrder(conversations);
        locks.verify(conversations).lockUser(1);
        locks.verify(conversations).lockUser(2);
    }

    @Test
    void cannotOpenAConversationWithSelfOrDisabledUser() {
        assertThatThrownBy(() -> access.lockPair(1, 1)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(conversations);
        when(conversations.lockUser(1)).thenReturn(true);
        when(conversations.lockUser(2)).thenReturn(false);
        assertThatThrownBy(() -> access.lockPair(1, 2)).isInstanceOf(BusinessException.class);
    }
}
