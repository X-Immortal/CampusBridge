package com.campusbridge.core.chat.service;

import com.campusbridge.core.chat.entity.Conversation;
import com.campusbridge.core.chat.mapper.ConversationMapper;
import com.campusbridge.core.chat.mapper.UserBlockMapper;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ChatAccess {
    private final ConversationMapper conversations;
    private final UserBlockMapper blocks;

    public Conversation owned(long id, long userId) {
        Conversation row = conversations.owned(id, userId);
        if (row == null) {
            throw new BusinessException(ErrorCode.CONV_001_NOT_FOUND);
        }
        return row;
    }

    public void lockPair(long a, long b) {
        if (a == b) {
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR, "请选择其他用户");
        }
        if (!Boolean.TRUE.equals(conversations.lockUser(Math.min(a, b)))
                || !Boolean.TRUE.equals(conversations.lockUser(Math.max(a, b)))) {
            throw new BusinessException(ErrorCode.USER_001_NOT_FOUND);
        }
    }

    public void checkBlocks(long a, long b) {
        if (blocks.existsEitherDirection(a, b)) {
            throw new BusinessException(ErrorCode.CONV_003_BLOCKED);
        }
    }
}
