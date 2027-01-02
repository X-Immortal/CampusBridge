package com.campusbridge.chat.service.impl;

import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.account.service.UserFollowService;
import com.campusbridge.chat.dto.view.BlockStatusView;
import com.campusbridge.chat.dto.view.UserBlockView;
import com.campusbridge.chat.entity.UserBlock;
import com.campusbridge.chat.mapper.UserBlockMapper;
import com.campusbridge.chat.service.BlockService;
import com.campusbridge.chat.service.ChatAccess;
import java.util.UUID;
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
    private final UserFollowService follows;
    private final ApiPaths apiPaths;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BlockStatusView blockUser(UUID currentUserId, UUID blockedUserId) {
        access.lockPair(currentUserId, blockedUserId);
        if (!userBlockMapper.exists(currentUserId, blockedUserId)) {
            UserBlock block = new UserBlock();
            block.setBlockerId(currentUserId);
            block.setBlockedId(blockedUserId);
            if (userBlockMapper.insert(block) != 1) {
                throw new IllegalStateException("拉黑记录写入失败");
            }
        }
        follows.unfollowBoth(currentUserId, blockedUserId);
        return new BlockStatusView(true);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void unblockUser(UUID currentUserId, UUID blockedUserId) {
        access.lockExistingPair(currentUserId, blockedUserId);
        userBlockMapper.delete(currentUserId, blockedUserId);
    }

    @Override
    public List<UserBlockView> getBlockedUsers(UUID currentUserId) {
        return userBlockMapper.selectBlockedUsers(currentUserId).stream().map(row -> row.toView(apiPaths)).toList();
    }

    @Override
    public BlockStatusView checkBlock(
            UUID currentUserId,
            UUID targetUserId) {
        boolean blocked = userBlockMapper.exists(currentUserId, targetUserId);
        return new BlockStatusView(blocked);
    }
}
