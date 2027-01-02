package com.campusbridge.chat.service;

import com.campusbridge.chat.dto.view.BlockStatusView;
import com.campusbridge.chat.dto.view.UserBlockView;
import java.util.List;
import java.util.UUID;

public interface BlockService {
    BlockStatusView blockUser(UUID currentUserId, UUID blockedUserId);

    void unblockUser(UUID currentUserId, UUID blockedUserId);

    List<UserBlockView> getBlockedUsers(UUID currentUserId);

    BlockStatusView checkBlock(UUID currentUserId, UUID targetUserId);
}
