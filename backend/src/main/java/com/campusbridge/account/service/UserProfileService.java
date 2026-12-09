package com.campusbridge.account.service;

import com.campusbridge.account.dto.request.UpdateUserProfileRequest;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.account.dto.view.PublicUserProfile;
import com.campusbridge.account.dto.view.UserProfileView;
import com.campusbridge.account.dto.view.UserView;
import org.springframework.web.multipart.MultipartFile;

public interface UserProfileService {
    UserView getCurrentUser(Long currentUserId);

    UserProfileView getMyProfile(Long currentUserId);

    UserProfileView updateMyProfile(Long currentUserId, UpdateUserProfileRequest request);

    PublicUserProfile getPublicProfile(long userId);

    FileContent readAvatar(Long userId);

    String updateAvatar(Long currentUserId, MultipartFile file);
}
