package com.campusbridge.account.service;

import com.campusbridge.account.dto.request.UpdateUserProfileRequest;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.account.dto.view.PublicUserProfile;
import com.campusbridge.account.dto.view.UserProfileView;
import com.campusbridge.account.dto.view.UserView;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

public interface UserProfileService {
    UserView getCurrentUser(UUID currentUserId);

    UserProfileView getMyProfile(UUID currentUserId);

    UserProfileView updateMyProfile(UUID currentUserId, UpdateUserProfileRequest request);

    PublicUserProfile getPublicProfile(UUID userId);

    FileContent readAvatar(UUID userId);

    String updateAvatar(UUID currentUserId, MultipartFile file);
}
