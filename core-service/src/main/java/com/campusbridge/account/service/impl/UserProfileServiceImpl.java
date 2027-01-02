package com.campusbridge.account.service.impl;

import com.campusbridge.account.dto.request.UpdateUserProfileRequest;
import com.campusbridge.account.dto.view.PublicUserProfile;
import com.campusbridge.account.dto.view.UserProfileView;
import com.campusbridge.account.dto.view.UserView;
import com.campusbridge.account.entity.CampusVerification;
import com.campusbridge.account.entity.User;
import com.campusbridge.account.entity.UserProfile;
import com.campusbridge.account.enums.VerificationStatus;
import com.campusbridge.account.mapper.CampusVerificationMapper;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.account.mapper.UserProfileMapper;
import com.campusbridge.account.security.IdentityCipher;
import com.campusbridge.account.service.UserProfileService;
import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ContentBlockedException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.event.AvatarReplaced;
import com.campusbridge.file.service.FileService;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class UserProfileServiceImpl implements UserProfileService {
    private final UserMapper userMapper;
    private final UserProfileMapper userProfileMapper;
    private final ContentChecker checker;
    private final IdentityCipher cipher;
    private final ApplicationEventPublisher events;
    private final CampusVerificationMapper campusVerificationMapper;
    private final FileService fileService;
    private final ApiPaths apiPaths;

    @Override
    public UserView getCurrentUser(UUID currentUserId) {
        User user = requireUser(currentUserId);
        return toUserView(user);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public UserProfileView getMyProfile(UUID currentUserId) {
        UserProfile profile = requireProfile(currentUserId);
        return toProfileView(profile, currentUserId);
    }

    @Override
    @Transactional
    public UserProfileView updateMyProfile(
            UUID currentUserId,
            UpdateUserProfileRequest request) {
        requireUserForUpdate(currentUserId);

        UserProfile profile = requireProfile(currentUserId);
        var interests = tagsOrEmpty(request.interestTags());
        var skills = tagsOrEmpty(request.skillTags());
        var fields = new ArrayList<String>();
        fields.add(request.nickname());
        fields.add(request.bio());
        fields.add(request.college());
        fields.addAll(interests);
        fields.addAll(skills);
        var result = checker.check(ContentChecker.Mode.IMMEDIATE, fields.toArray(String[]::new));
        ContentBlockedException.requireAllowed(result);
        profile.setNickname(request.nickname());
        profile.setBio(request.bio());
        profile.setCampus(request.campus());
        profile.setCollege(request.college());
        profile.setInterestTags(interests);
        profile.setSkillTags(skills);

        int affectedRows = userProfileMapper.updateById(profile);
        if (affectedRows != 1) {
            throw new BusinessException(
                    ErrorCode.INTERNAL_ERROR,
                    "保存个人资料失败");
        }

        return toProfileView(profile, currentUserId);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PublicUserProfile getPublicProfile(UUID userId) {
        requireUser(userId);
        UserProfile profile = requireProfile(userId);
        return new PublicUserProfile(profile.getUserId(), profile.getNickname(),
                apiPaths.avatar(profile.getUserId(), profile.getAvatarFileId()),
                profile.getBio(), profile.getCampus(), profile.getCollege(),
                tagsOrEmpty(profile.getInterestTags()), tagsOrEmpty(profile.getSkillTags()));
    }

    @Override
    @Transactional
    public String updateAvatar(UUID currentUserId, MultipartFile file) {
        requireUserForUpdate(currentUserId);
        UserProfile profile = requireProfile(currentUserId);
        UUID previous = profile.getAvatarFileId();
        var saved = fileService.save(currentUserId, FilePurpose.AVATAR, file);
        profile.setAvatarFileId(saved.getId());
        if (userProfileMapper.updateById(profile) != 1) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "保存头像失败");
        }
        if (previous != null && !previous.equals(saved.getId())) {
            events.publishEvent(new AvatarReplaced(previous));
        }
        return apiPaths.avatar(profile.getUserId(), profile.getAvatarFileId());
    }

    @Override
    public FileContent readAvatar(UUID userId) {
        requireUser(userId);
        UserProfile profile = userProfileMapper.selectByUserId(userId);
        if (profile == null || profile.getAvatarFileId() == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND, "头像文件不存在");
        }
        return fileService.read(profile.getAvatarFileId());
    }

    private void requireUserForUpdate(UUID userId) {
        if (userId == null || userMapper.selectByIdForUpdate(userId) == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
    }

    private User requireUser(UUID userId) {
        if (userId == null) {
            throw new BusinessException(
                    ErrorCode.INVALID_REQUEST,
                    "userId must not be null");
        }

        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return user;
    }

    private UserProfile requireProfile(UUID userId) {
        UserProfile profile = userProfileMapper.selectByUserId(userId);
        if (profile == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND, "未找到资料档案");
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

    private UserProfileView toProfileView(UserProfile profile, UUID userId) {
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
                apiPaths.avatar(profile.getUserId(), profile.getAvatarFileId()),
                maskedNumber(verification),
                tagsOrEmpty(profile.getInterestTags()),
                tagsOrEmpty(profile.getSkillTags()),
                verified);
    }

    private String maskedNumber(CampusVerification verification) {
        if (verification == null) {
            return null;
        }
        String number = cipher.decrypt(verification.getStudentNumberCipher());
        return "*".repeat(number.length() - 4) + number.substring(number.length() - 4);
    }

    private static List<String> tagsOrEmpty(List<String> tags) {
        return tags == null ? List.of() : tags.stream().filter(Objects::nonNull).toList();
    }
}
