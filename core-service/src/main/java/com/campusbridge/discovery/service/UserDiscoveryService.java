package com.campusbridge.discovery.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.discovery.dto.view.UserHomepageView;
import com.campusbridge.task.dto.view.PublicTaskSummary;

public interface UserDiscoveryService {
    UserHomepageView getUserHomepage(long userId, Long viewer);

    PagedResult<PublicTaskSummary> publicTasks(long userId, int page, int size);

    PagedResult<PostView> publicPosts(long userId, Long viewer,
            String keyword, String tag, PostStatus status, int page, int size);
}
