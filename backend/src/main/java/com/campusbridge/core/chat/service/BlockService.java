package com.campusbridge.core.chat.service;

import com.campusbridge.core.chat.dto.view.BlockStatusView;
import com.campusbridge.core.chat.entity.UserBlock;
import com.campusbridge.core.chat.mapper.UserBlockMapper;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BlockService {
    private final UserBlockMapper userBlockMapper;
    private final ChatAccess access;

    @Transactional
    public String blockUser(
            Long currentUserId,
            Long blockedUserId) {
        access.lockPair(currentUserId, blockedUserId);
        if (userBlockMapper.exists(currentUserId, blockedUserId)) {
            return "已经拉黑该用户";
        }
        UserBlock block = new UserBlock();
        block.setBlockerId(currentUserId);
        block.setBlockedId(blockedUserId);
        block.setCreatedAt(LocalDateTime.now());
        userBlockMapper.insert(block);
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
