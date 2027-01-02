package com.campusbridge.account.service;

import com.campusbridge.account.dto.view.UserSearchView;
import com.campusbridge.common.page.PagedResult;
import java.time.LocalDateTime;
import java.util.UUID;

public interface AccountReadService {
    record PairAvailability(LocalDateTime checkedAt, boolean actorAvailable, boolean peerAvailable) {
    }

    PairAvailability lockPairAvailability(UUID actorId, UUID peerId);
    boolean exists(UUID userId);
    boolean enabled(UUID userId);
    boolean verified(UUID userId);

    PagedResult<UserSearchView> search(UUID viewer, String keyword, int page, int size);
}
