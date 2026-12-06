package com.campusbridge.core.discovery.service;

import com.campusbridge.core.account.service.AccountReadService;
import com.campusbridge.core.account.service.UserProfileService;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.discovery.dto.view.UserHomepageView;
import com.campusbridge.core.review.service.ReviewService;
import com.campusbridge.core.task.dto.view.PublicTaskSummary;
import com.campusbridge.core.task.service.PublicTaskSummaryService;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserDiscoveryService {
    private final UserProfileService profiles;
    private final AccountReadService accounts;
    private final ReviewService reviews;
    private final PublicTaskSummaryService tasks;

    public UserHomepageView getUserHomepage(long userId) {
        var profile = profiles.getPublicProfile(userId);
        var reputation = reviews.publicReputations(Set.of(userId)).get(userId);
        return new UserHomepageView(profile.userId(), profile.nickname(), profile.avatarUrl(), profile.bio(),
                profile.campus(), profile.college(), reputation.verified(), reputation.creditLevel(),
                reputation.creditScore(), profile.interestTags(), profile.skillTags(), reputation.reviewSummary());
    }

    public PagedResult<PublicTaskSummary> publicTasks(long userId, int page, int size) {
        if (!accounts.exists(userId)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return tasks.list(userId, page, size);
    }
}
