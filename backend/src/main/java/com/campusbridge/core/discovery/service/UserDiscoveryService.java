package com.campusbridge.core.discovery.service;

import com.campusbridge.core.account.service.AccountReadService;
import com.campusbridge.core.account.service.UserFollowService;
import com.campusbridge.core.account.service.UserProfileService;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.discovery.dto.view.UserHomepageView;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.community.enums.PostStatus;
import com.campusbridge.core.community.service.PostService;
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
    private final PostService posts;

    private final UserFollowService follows;

    public UserHomepageView getUserHomepage(long userId, Long viewer) {
        var profile = profiles.getPublicProfile(userId);
        var reputation = reviews.publicReputations(Set.of(userId)).get(userId);
        var connections = follows.summary(userId, viewer);
        return new UserHomepageView(profile.userId(), profile.nickname(), profile.avatarUrl(), profile.bio(),
                profile.campus(), profile.college(), reputation.verified(), reputation.creditLevel(),
                reputation.creditScore(), profile.interestTags(), profile.skillTags(), reputation.reviewSummary(),
                connections.followingCount(), connections.followerCount(), connections.followedByCurrentUser(),
                connections.mutualFollow());
    }

    public PagedResult<PublicTaskSummary> publicTasks(long userId, int page, int size) {
        requireUser(userId);
        return tasks.list(userId, page, size);
    }

    public PagedResult<PostView> publicPosts(long userId,
            String keyword, String tag, PostStatus status, int page, int size) {
        requireUser(userId);
        return posts.listByAuthor(userId, true, keyword, tag, status, page, size);
    }

    private void requireUser(long userId) {
        if (!accounts.exists(userId)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
    }
}
