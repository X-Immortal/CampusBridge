package com.campusbridge.core.account.service.impl;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.account.dto.request.UpdateUserProfileRequest;
import com.campusbridge.core.account.dto.view.UserHomepageView;
import com.campusbridge.core.account.dto.view.UserProfileView;
import com.campusbridge.core.account.dto.view.UserView;
import com.campusbridge.core.account.entity.CampusVerification;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.credit.entity.UserCredit;
import com.campusbridge.core.account.entity.UserProfile;
import com.campusbridge.core.account.enums.VerificationStatus;
import com.campusbridge.core.account.mapper.CampusVerificationMapper;
import com.campusbridge.core.credit.mapper.UserCreditMapper;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.account.mapper.UserProfileMapper;
import com.campusbridge.core.account.service.UserProfileService;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.file.enums.FilePurpose;
import com.campusbridge.core.file.dto.FileContent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserProfileServiceImpl implements UserProfileService {
    private final UserMapper userMapper;
    private final UserProfileMapper userProfileMapper;
    private final ObjectMapper objectMapper;
    private final UserCreditMapper userCreditMapper;
    private final CampusVerificationMapper campusVerificationMapper;
    private final FileService fileService;

    @Override
    public UserView getCurrentUser(Long currentUserId) {
        User user = requireUser(currentUserId);
        return toUserView(user);
    }

    @Override
    @Transactional
    public UserProfileView getMyProfile(Long currentUserId) {
        requireUserForUpdate(currentUserId);
        UserProfile profile = getOrCreateProfile(currentUserId);
        return toProfileView(profile, currentUserId);
    }

    @Override
    @Transactional
    public UserProfileView updateMyProfile(
            Long currentUserId,
            UpdateUserProfileRequest request) {
        requireUserForUpdate(currentUserId);

        UserProfile profile = getOrCreateProfile(currentUserId);
        profile.setNickname(request.getNickname());
        profile.setBio(request.getBio());
        profile.setCampus(request.getCampus());
        profile.setCollege(request.getCollege());
        profile.setContactInfo(request.getContactInfo());
        profile.setInterestTags(toJson(request.getInterestTags()));
        profile.setSkillTags(toJson(request.getSkillTags()));
        profile.setUpdatedAt(LocalDateTime.now());

        int affectedRows = userProfileMapper.updateById(profile);
        if (affectedRows != 1) {
            throw new BusinessException(
                    ErrorCode.COMMON_999_INTERNAL_ERROR,
                    "Failed to update user profile");
        }

        return toProfileView(profile, currentUserId);
    }

    @Override
    public UserHomepageView getUserHomepage(Long userId) {
        User user = requireUser(userId);
        UserProfile profile = getProfileOrEmpty(user.getId());
        UserCredit credit = userCreditMapper.selectByUserId(user.getId());
        CampusVerification verification =
                campusVerificationMapper.selectLatestByUserId(user.getId());

        int points = credit == null || credit.getPoints() == null
                ? 0
                : credit.getPoints();
        int creditLevel = credit == null || credit.getLevel() == null
                ? 1
                : credit.getLevel();
        boolean verified = verification != null
                && verification.getStatus() == VerificationStatus.VERIFIED;

        return new UserHomepageView(
                profile.getUserId(),
                profile.getNickname(),
                profile.getAvatarUrl(),
                profile.getBio(),
                profile.getCampus(),
                profile.getCollege(),
                verified,
                creditLevel,
                points,
                parseTags(profile.getInterestTags()),
                parseTags(profile.getSkillTags()));
    }

    @Override
    @Transactional
    public String updateAvatar(Long currentUserId, MultipartFile file) {
        requireUserForUpdate(currentUserId);
        UserProfile profile = getOrCreateProfile(currentUserId);
        var saved = fileService.save(currentUserId, FilePurpose.AVATAR, file);
        profile.setAvatarFileId(saved.getId());
        profile.setUpdatedAt(LocalDateTime.now());
        if (userProfileMapper.updateById(profile) != 1) {
            throw new BusinessException(ErrorCode.COMMON_999_INTERNAL_ERROR, "Failed to update avatar");
        }
        return profile.getAvatarUrl();
    }

    @Override
    public FileContent readAvatar(Long userId) {
        requireUser(userId);
        UserProfile profile = userProfileMapper.selectByUserId(userId);
        if (profile == null || profile.getAvatarFileId() == null) {
            throw new BusinessException(ErrorCode.USER_001_NOT_FOUND, "Avatar not found");
        }
        return fileService.read(profile.getAvatarFileId());
    }

    private void requireUserForUpdate(Long userId) {
        if (userId == null || userMapper.selectByIdForUpdate(userId) == null) {
            throw new BusinessException(ErrorCode.USER_001_NOT_FOUND);
        }
    }

    private User requireUser(Long userId) {
        if (userId == null) {
            throw new BusinessException(
                    ErrorCode.COMMON_001_VALIDATION_ERROR,
                    "userId must not be null");
        }

        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_001_NOT_FOUND);
        }
        return user;
    }

    private UserProfile getOrCreateProfile(Long userId) {
        UserProfile profile = userProfileMapper.selectByUserId(userId);
        if (profile != null) {
            return profile;
        }

        LocalDateTime now = LocalDateTime.now();
        UserProfile newProfile = new UserProfile();
        newProfile.setUserId(userId);
        newProfile.setInterestTags("[]");
        newProfile.setSkillTags("[]");
        newProfile.setCreatedAt(now);
        newProfile.setUpdatedAt(now);

        int affectedRows = userProfileMapper.insert(newProfile);
        if (affectedRows != 1) {
            throw new BusinessException(
                    ErrorCode.COMMON_999_INTERNAL_ERROR,
                    "Failed to create user profile");
        }
        return newProfile;
    }

    private UserProfile getProfileOrEmpty(Long userId) {
        UserProfile profile = userProfileMapper.selectByUserId(userId);
        if (profile != null) {
            return profile;
        }

        UserProfile emptyProfile = new UserProfile();
        emptyProfile.setUserId(userId);
        emptyProfile.setInterestTags("[]");
        emptyProfile.setSkillTags("[]");
        return emptyProfile;
    }

    private UserView toUserView(User user) {
        return new UserView(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                user.getEnabled() != null && user.getEnabled() == 1,
                user.getCreatedAt());
    }

    private UserProfileView toProfileView(UserProfile profile, Long userId) {
        UserCredit credit = userCreditMapper.selectByUserId(userId);
        CampusVerification verification =
                campusVerificationMapper.selectLatestByUserId(userId);

        int points = credit == null || credit.getPoints() == null
                ? 0
                : credit.getPoints();
        int creditLevel = credit == null || credit.getLevel() == null
                ? 1
                : credit.getLevel();
        boolean verified = verification != null
                && verification.getStatus() == VerificationStatus.VERIFIED;

        return new UserProfileView(
                profile.getUserId(),
                profile.getNickname(),
                profile.getBio(),
                profile.getCampus(),
                profile.getCollege(),
                profile.getAvatarUrl(),
                profile.getContactInfo(),
                parseTags(profile.getInterestTags()),
                parseTags(profile.getSkillTags()),
                verified,
                creditLevel,
                points);
    }

    private String toJson(List<String> tags) {
        try {
            return objectMapper.writeValueAsString(
                    tags == null ? List.of() : tags);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(
                    ErrorCode.COMMON_999_INTERNAL_ERROR,
                    "Failed to serialize tags");
        }
    }

    private List<String> parseTags(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(
                    json,
                    new TypeReference<List<String>>() {});
        } catch (JsonProcessingException ex) {
            return new ArrayList<>();
        }
    }
}
