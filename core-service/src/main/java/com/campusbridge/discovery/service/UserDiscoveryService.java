package com.campusbridge.discovery.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.discovery.dto.view.UserHomepageView;
import com.campusbridge.task.dto.view.PublicTaskSummary;
import java.util.UUID;

public interface UserDiscoveryService {
    UserHomepageView getUserHomepage(UUID userId, UUID viewer);

    PagedResult<PublicTaskSummary> publicTasks(UUID userId, int page, int size);

    PagedResult<PostView> publicPosts(UUID userId, UUID viewer,
            String keyword, String tag, PostStatus status, int page, int size);
}
