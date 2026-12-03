package com.campusbridge.core.service;

import com.campusbridge.core.dto.request.UpdateUserProfileRequest;
import com.campusbridge.core.file.FileContent;
import com.campusbridge.core.dto.view.UserHomepageView;
import com.campusbridge.core.dto.view.UserProfileView;
import com.campusbridge.core.dto.view.UserView;
import org.springframework.web.multipart.MultipartFile;

public interface UserProfileService {
    UserView getCurrentUser(Long currentUserId);

    UserProfileView getMyProfile(Long currentUserId);

    UserProfileView updateMyProfile(Long currentUserId, UpdateUserProfileRequest request);

    UserHomepageView getUserHomepage(Long userId);

    FileContent readAvatar(Long userId);

    String updateAvatar(Long currentUserId, MultipartFile file);
}
