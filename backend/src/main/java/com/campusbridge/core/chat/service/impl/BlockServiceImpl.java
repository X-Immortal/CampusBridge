package com.campusbridge.core.chat.service.impl;

import com.campusbridge.core.chat.dto.view.BlockStatusView;
import com.campusbridge.core.chat.dto.view.UserBlockView;
import com.campusbridge.core.chat.entity.UserBlock;
import com.campusbridge.core.chat.mapper.UserBlockMapper;
import com.campusbridge.core.chat.service.BlockService;
import com.campusbridge.core.chat.service.ChatAccess;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BlockServiceImpl implements BlockService {
    private final UserBlockMapper userBlockMapper;
    private final ChatAccess access;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BlockStatusView blockUser(Long currentUserId, Long blockedUserId) {
        access.lockPair(currentUserId, blockedUserId);
        if (userBlockMapper.exists(currentUserId, blockedUserId)) {
            return new BlockStatusView(true);
        }
        UserBlock block = new UserBlock();
        block.setBlockerId(currentUserId);
        block.setBlockedId(blockedUserId);
        if (userBlockMapper.insert(block) != 1) {
            throw new IllegalStateException("拉黑记录写入失败");
        }
        return new BlockStatusView(true);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void unblockUser(Long currentUserId, Long blockedUserId) {
        access.lockExistingPair(currentUserId, blockedUserId);
        userBlockMapper.delete(currentUserId, blockedUserId);
    }

    @Override
    public List<UserBlockView> getBlockedUsers(Long currentUserId) {
        return userBlockMapper.selectBlockedIds(currentUserId).stream().map(UserBlockView::from).toList();
    }

    @Override
    public BlockStatusView checkBlock(
            Long currentUserId,
            Long targetUserId) {
        boolean blocked = userBlockMapper.exists(currentUserId, targetUserId);
        return new BlockStatusView(blocked);
    }
}
