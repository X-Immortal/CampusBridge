package com.campusbridge.core.chat.service;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.chat.dto.view.BlockStatusView;
import com.campusbridge.core.chat.entity.UserBlock;
import com.campusbridge.core.chat.mapper.UserBlockMapper;
import com.campusbridge.core.account.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BlockService {
    private final UserBlockMapper userBlockMapper;
    private final UserMapper userMapper;

    public String blockUser(
            Long currentUserId,
            Long blockedUserId) {
        if (currentUserId.equals(blockedUserId)) {
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR, "不能拉黑自己");
        }
        if (userMapper.selectById(blockedUserId) == null) {
            throw new BusinessException(ErrorCode.USER_001_NOT_FOUND);
        }
        if (userBlockMapper.exists(currentUserId, blockedUserId)) {
            return "已经拉黑该用户";
        }
        UserBlock block = new UserBlock();
        block.setBlockerId(currentUserId);
        block.setBlockedId(blockedUserId);
        block.setCreatedAt(LocalDateTime.now());
        try {
            userBlockMapper.insert(block);
        } catch (DuplicateKeyException ignored) {
            return "已经拉黑该用户";
        }
        return "已拉黑该用户";
    }

    public String unblockUser(
            Long currentUserId,
            Long blockedUserId) {
        userBlockMapper.delete(currentUserId, blockedUserId);
        return "已取消拉黑";
    }

    public List<UserBlock> getBlockedUsers(Long currentUserId) {
        List<UserBlock> blocks = userBlockMapper.selectBlockedIds(currentUserId);
        return blocks;
    }

    public BlockStatusView checkBlock(
            Long currentUserId,
            Long targetUserId) {
        boolean blocked = userBlockMapper.exists(currentUserId, targetUserId);
        return new BlockStatusView(blocked);
    }
}
