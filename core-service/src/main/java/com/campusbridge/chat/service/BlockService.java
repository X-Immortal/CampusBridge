package com.campusbridge.chat.service;

import com.campusbridge.chat.dto.view.BlockStatusView;
import com.campusbridge.chat.dto.view.UserBlockView;
import java.util.List;

public interface BlockService {
    BlockStatusView blockUser(Long currentUserId, Long blockedUserId);

    void unblockUser(Long currentUserId, Long blockedUserId);

    List<UserBlockView> getBlockedUsers(Long currentUserId);

    BlockStatusView checkBlock(Long currentUserId, Long targetUserId);
}
