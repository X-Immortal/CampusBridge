package com.campusbridge.discovery.service.impl;

import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.account.service.UserFollowService;
import com.campusbridge.account.service.UserProfileService;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.community.service.PostService;
import com.campusbridge.discovery.dto.view.UserHomepageView;
import com.campusbridge.discovery.service.UserDiscoveryService;
import com.campusbridge.review.service.ReviewService;
import com.campusbridge.task.dto.view.PublicTaskSummary;
import com.campusbridge.task.service.PublicTaskSummaryService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class UserDiscoveryServiceImpl implements UserDiscoveryService {
    private final UserProfileService profiles;
    private final AccountReadService accounts;
    private final ReviewService reviews;
    private final PublicTaskSummaryService tasks;
    private final PostService posts;
    private final UserFollowService follows;

    @Override
    public UserHomepageView getUserHomepage(UUID userId, UUID viewer) {
        var profile = profiles.getPublicProfile(userId);
        var summary = reviews.publicSummary(userId);
        var connections = follows.summary(userId, viewer);
        return new UserHomepageView(profile.userId(), profile.nickname(), profile.avatarUrl(), profile.bio(),
                profile.campus(), profile.college(), accounts.verified(userId), profile.interestTags(),
                profile.skillTags(), summary,
                connections.followingCount(), connections.followerCount(), connections.followedByCurrentUser(),
                connections.mutualFollow());
    }

    @Override
    public PagedResult<PublicTaskSummary> publicTasks(UUID userId, int page, int size) {
        requireUser(userId);
        return tasks.list(userId, page, size);
    }

    @Override
    public PagedResult<PostView> publicPosts(UUID userId, UUID viewer,
            String keyword, String tag, PostStatus status, int page, int size) {
        requireUser(userId);
        return posts.listByAuthor(userId, viewer, true, keyword, tag, status, page, size);
    }

    private void requireUser(UUID userId) {
        if (!accounts.exists(userId)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
    }
}
