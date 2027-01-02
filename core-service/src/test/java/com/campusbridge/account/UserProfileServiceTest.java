package com.campusbridge.account;

import com.campusbridge.account.dto.request.UpdateUserProfileRequest;
import com.campusbridge.account.entity.User;
import com.campusbridge.account.entity.UserProfile;
import com.campusbridge.account.mapper.CampusVerificationMapper;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.account.mapper.UserProfileMapper;
import com.campusbridge.account.security.IdentityCipher;
import com.campusbridge.account.service.impl.UserProfileServiceImpl;
import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.web.ApiPaths;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserProfileServiceTest {
    private final UserMapper users = mock(UserMapper.class);
    private final UserProfileMapper profiles = mock(UserProfileMapper.class);
    private final UserProfileServiceImpl service = new UserProfileServiceImpl(users, profiles,
            new ContentChecker(), new IdentityCipher("test"), null,
            mock(CampusVerificationMapper.class), null, new ApiPaths("/api/v1"));

    @Test
    void profileUpdatesCheckPublicTextAndStoreTags() {
        var profile = new UserProfile();
        profile.setUserId(uid(7));
        when(users.selectByIdForUpdate(uid(7))).thenReturn(new User());
        when(profiles.selectByUserId(uid(7))).thenReturn(profile);
        when(profiles.updateById(profile)).thenReturn(1);
        for (var rejected : List.of(
                new UpdateUserProfileRequest("公开昵称", "加我", null, null, null, null),
                new UpdateUserProfileRequest("公开昵称", null, null, "13900001111", null, null),
                new UpdateUserProfileRequest("公开昵称", null, null, null, List.of("加我"), null),
                new UpdateUserProfileRequest("公开昵称", null, null, null, null, List.of("加我")))) {
            assertRejected(ErrorCode.CONTENT_BLOCKED, () -> service.updateMyProfile(uid(7), rejected));
        }
        var request = new UpdateUserProfileRequest("公开昵称", null, null, null, null, List.of("数学"));
        assertThat(service.updateMyProfile(uid(7), request).skillTags()).containsExactly("数学");
        verify(profiles).updateById(profile);
    }

    @Test
    void profileViewsOmitNullElementsInStoredTags() {
        var profile = new UserProfile();
        profile.setUserId(uid(7));
        profile.setInterestTags(Arrays.asList(null, "绘画"));
        profile.setSkillTags(Arrays.asList("数学", null));
        when(users.selectById(uid(7))).thenReturn(new User());
        when(profiles.selectByUserId(uid(7))).thenReturn(profile);
        assertThat(service.getMyProfile(uid(7)).interestTags()).containsExactly("绘画");
        assertThat(service.getPublicProfile(uid(7)).skillTags()).containsExactly("数学");
    }

    @Test
    void missingUserCannotChangeAvatar() {
        assertRejected(ErrorCode.USER_NOT_FOUND, () -> service.updateAvatar(uid(7), null));
    }
}
