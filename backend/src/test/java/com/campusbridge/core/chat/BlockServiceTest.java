package com.campusbridge.core.chat;

import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.chat.entity.UserBlock;
import com.campusbridge.core.chat.mapper.UserBlockMapper;
import com.campusbridge.core.chat.service.BlockService;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BlockServiceTest {
    @Mock
    private UserBlockMapper blocks;
    @Mock
    private UserMapper users;
    @InjectMocks
    private BlockService service;

    @Test
    void cannotBlockSelf() {
        assertThatThrownBy(() -> service.blockUser(1L, 1L))
                .isInstanceOfSatisfying(BusinessException.class, error ->
                        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.COMMON_001_VALIDATION_ERROR));
        verifyNoInteractions(users, blocks);
    }

    @Test
    void cannotBlockMissingUser() {
        assertThatThrownBy(() -> service.blockUser(1L, 2L))
                .isInstanceOfSatisfying(BusinessException.class, error ->
                        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.USER_001_NOT_FOUND));
        verifyNoInteractions(blocks);
    }

    @Test
    void blockingStoresTheCurrentUserAsOwner() {
        when(users.selectById(2L)).thenReturn(new User());
        when(blocks.insert(any(UserBlock.class))).thenAnswer(invocation -> {
            UserBlock block = invocation.getArgument(0);
            assertThat(block.getBlockerId()).isEqualTo(1L);
            assertThat(block.getBlockedId()).isEqualTo(2L);
            return 1;
        });
        assertThat(service.blockUser(1L, 2L)).isEqualTo("已拉黑该用户");
        verify(blocks).insert(any(UserBlock.class));
    }

    @Test
    void repeatedConcurrentBlockReturnsTheExistingResult() {
        when(users.selectById(2L)).thenReturn(new User());
        when(blocks.insert(any(UserBlock.class))).thenThrow(new DuplicateKeyException("duplicate block"));
        assertThat(service.blockUser(1L, 2L)).isEqualTo("已经拉黑该用户");
    }
}
