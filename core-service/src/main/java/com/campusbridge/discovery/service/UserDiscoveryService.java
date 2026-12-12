package com.campusbridge.discovery.service;

import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.account.service.UserFollowService;
import com.campusbridge.account.service.UserProfileService;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.discovery.dto.view.UserHomepageView;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.community.service.PostService;
import com.campusbridge.review.service.ReviewService;
import com.campusbridge.task.dto.view.PublicTaskSummary;
import com.campusbridge.task.service.PublicTaskSummaryService;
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

    public PagedResult<PostView> publicPosts(long userId, Long viewer,
            String keyword, String tag, PostStatus status, int page, int size) {
        requireUser(userId);
        return posts.listByAuthor(userId, viewer, true, keyword, tag, status, page, size);
    }

    private void requireUser(long userId) {
        if (!accounts.exists(userId)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
    }
}
