package com.campusbridge.account.service;

import com.campusbridge.account.dto.view.UserSearchView;
import com.campusbridge.common.page.PagedResult;
import java.time.LocalDateTime;

public interface AccountReadService {
    record PairAvailability(LocalDateTime checkedAt, boolean actorAvailable, boolean peerAvailable) {
    }

    PairAvailability lockPairAvailability(long actorId, long peerId);
    boolean exists(long userId);
    boolean enabled(long userId);
    boolean verified(long userId);

    PagedResult<UserSearchView> search(long viewer, String keyword, int page, int size);
}
