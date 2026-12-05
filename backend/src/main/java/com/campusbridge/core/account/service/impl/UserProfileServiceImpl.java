package com.campusbridge.core.account.service.impl;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.account.dto.request.UpdateUserProfileRequest;
import com.campusbridge.core.account.dto.view.UserHomepageView;
import com.campusbridge.core.account.dto.view.UserProfileView;
import com.campusbridge.core.account.dto.view.UserView;
import com.campusbridge.core.account.dto.view.PublicTaskSummary;
import com.campusbridge.core.account.mapper.PublicTaskSummaryMapper;
import com.campusbridge.core.common.PagedResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.account.entity.CampusVerification;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.security.IdentityCipher;
import com.campusbridge.core.common.contentcheck.ContentChecker;
import com.campusbridge.core.file.event.AvatarReplaced;
import org.springframework.context.ApplicationEventPublisher;
import com.campusbridge.core.account.entity.UserProfile;
import com.campusbridge.core.account.enums.VerificationStatus;
import com.campusbridge.core.account.mapper.CampusVerificationMapper;
import com.campusbridge.core.credit.service.CreditLedger;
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
    private final PublicTaskSummaryMapper publicTasks;
    private final UserProfileMapper userProfileMapper;
    private final ObjectMapper objectMapper;
    private final CreditLedger creditLedger;
    private final ContentChecker checker;
    private final IdentityCipher cipher;
    private final ApplicationEventPublisher events;
    private final CampusVerificationMapper campusVerificationMapper;
    private final FileService fileService;

    @Override
    public UserView getCurrentUser(Long currentUserId) {
        User user = requireUser(currentUserId);
        return toUserView(user);
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfileView getMyProfile(Long currentUserId) {
        UserProfile profile = requireProfile(currentUserId);
        return toProfileView(profile, currentUserId);
    }

    @Override
    @Transactional
    public UserProfileView updateMyProfile(
            Long currentUserId,
            UpdateUserProfileRequest request) {
        requireUserForUpdate(currentUserId);

        UserProfile profile = requireProfile(currentUserId);
        if (checker.check(ContentChecker.Mode.IMMEDIATE, request.getNickname(), request.getBio())
                .verdict() == ContentChecker.Verdict.REJECT) {
            throw new BusinessException(ErrorCode.CONTENT_001_BLOCKED);
        }
        profile.setNickname(request.getNickname());
        profile.setBio(request.getBio());
        profile.setCampus(request.getCampus());
        profile.setCollege(request.getCollege());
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
        UserProfile profile = requireProfile(user.getId());
        var credit = creditLedger.profile(user.getId());
        CampusVerification verification =
                campusVerificationMapper.selectLatestByUserId(user.getId());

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
                credit.level(),
                credit.score(),
                parseTags(profile.getInterestTags()),
                parseTags(profile.getSkillTags()));
    }

    @Override
    @Transactional
    public String updateAvatar(Long currentUserId, MultipartFile file) {
        requireUserForUpdate(currentUserId);
        UserProfile profile = requireProfile(currentUserId);
        Long previous = profile.getAvatarFileId();
        var saved = fileService.save(currentUserId, FilePurpose.AVATAR, file);
        profile.setAvatarFileId(saved.getId());
        profile.setUpdatedAt(LocalDateTime.now());
        if (userProfileMapper.updateById(profile) != 1) {
            throw new BusinessException(ErrorCode.COMMON_999_INTERNAL_ERROR, "Failed to update avatar");
        }
        if (previous != null && !previous.equals(saved.getId())) {
            events.publishEvent(new AvatarReplaced(previous));
        }
        return profile.getAvatarUrl();
    }

    @Override
    public PagedResult<PublicTaskSummary> publicTasks(long userId, int page, int size) {
        requireUser(userId);
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(100, size));
        var rows = publicTasks.list(new Page<>(safePage, safeSize), userId);
        return new PagedResult<>(rows.getRecords(), safePage, safeSize, rows.getTotal());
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

    private UserProfile requireProfile(Long userId) {
        UserProfile profile = userProfileMapper.selectByUserId(userId);
        if (profile == null) {
            throw new BusinessException(ErrorCode.USER_001_NOT_FOUND, "未找到资料档案");
        }
        return profile;
    }

    private UserView toUserView(User user) {
        return new UserView(
                user.getId(),
                user.getEmail(),
                user.getRole(),
                user.getEnabled() != null && user.getEnabled() == 1,
                user.getCreatedAt());
    }

    private UserProfileView toProfileView(UserProfile profile, Long userId) {
        var credit = creditLedger.profile(userId);
        CampusVerification verification =
                campusVerificationMapper.selectLatestByUserId(userId);

        boolean verified = verification != null
                && verification.getStatus() == VerificationStatus.VERIFIED;

        return new UserProfileView(
                profile.getUserId(),
                profile.getNickname(),
                profile.getBio(),
                profile.getCampus(),
                profile.getCollege(),
                profile.getAvatarUrl(),
                maskedNumber(verification),
                parseTags(profile.getInterestTags()),
                parseTags(profile.getSkillTags()),
                verified,
                credit.level(),
                credit.score());
    }

    private String maskedNumber(CampusVerification verification) {
        if (verification == null) {
            return null;
        }
        String number = cipher.decrypt(verification.getStudentNumberCipher());
        return "*".repeat(number.length() - 4) + number.substring(number.length() - 4);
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
