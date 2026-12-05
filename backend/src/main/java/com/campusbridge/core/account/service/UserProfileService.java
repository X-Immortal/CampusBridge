package com.campusbridge.core.account.service;

import com.campusbridge.core.account.dto.request.UpdateUserProfileRequest;
import com.campusbridge.core.file.dto.view.FileContent;
import com.campusbridge.core.account.dto.view.UserHomepageView;
import com.campusbridge.core.account.dto.view.UserProfileView;
import com.campusbridge.core.account.dto.view.UserView;
import com.campusbridge.core.task.dto.view.PublicTaskSummary;
import com.campusbridge.core.common.PagedResult;
import org.springframework.web.multipart.MultipartFile;

public interface UserProfileService {
    UserView getCurrentUser(Long currentUserId);

    UserProfileView getMyProfile(Long currentUserId);

    UserProfileView updateMyProfile(Long currentUserId, UpdateUserProfileRequest request);

    UserHomepageView getUserHomepage(Long userId);

    PagedResult<PublicTaskSummary> publicTasks(long userId, int page, int size);

    FileContent readAvatar(Long userId);

    String updateAvatar(Long currentUserId, MultipartFile file);
}
