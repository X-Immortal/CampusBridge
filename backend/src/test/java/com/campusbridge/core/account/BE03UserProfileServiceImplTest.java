package com.campusbridge.core.account;

import com.campusbridge.core.account.dto.request.UpdateUserProfileRequest;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.entity.UserProfile;
import com.campusbridge.core.account.mapper.CampusVerificationMapper;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.account.mapper.UserProfileMapper;
import com.campusbridge.core.account.security.IdentityCipher;
import com.campusbridge.core.account.service.impl.UserProfileServiceImpl;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.contentcheck.ContentChecker;
import com.campusbridge.core.credit.dto.view.CreditProfile;
import com.campusbridge.core.credit.enums.CreditLevel;
import com.campusbridge.core.credit.service.CreditLedger;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BE03UserProfileServiceImplTest {
    private final UserMapper users = mock(UserMapper.class);
    private final UserProfileMapper profiles = mock(UserProfileMapper.class);
    private final CreditLedger credit = mock(CreditLedger.class);
    private final UserProfileServiceImpl service = new UserProfileServiceImpl(users, null, profiles, new ObjectMapper(),
            credit, new ContentChecker(), new IdentityCipher("test"), null,
            mock(CampusVerificationMapper.class), null, null);

    @Test
    void profileUpdatesCheckPublicTextAndStoreTags() {
        var profile = new UserProfile();
        profile.setUserId(7L);
        when(users.selectByIdForUpdate(7L)).thenReturn(new User());
        when(profiles.selectByUserId(7L)).thenReturn(profile);
        when(profiles.updateById(profile)).thenReturn(1);
        when(credit.profile(7L)).thenReturn(new CreditProfile(70, CreditLevel.of(70)));
        var request = new UpdateUserProfileRequest();
        request.setNickname("公开昵称");
        request.setBio("加我");
        assertThatThrownBy(() -> service.updateMyProfile(7L, request)).isInstanceOf(BusinessException.class);
        request.setBio(null);
        request.setSkillTags(List.of("数学"));
        assertThat(service.updateMyProfile(7L, request).getSkillTags()).containsExactly("数学");
        verify(profiles).updateById(profile);
    }

    @Test
    void missingUserCannotChangeAvatar() {
        assertThatThrownBy(() -> service.updateAvatar(7L, null)).isInstanceOf(BusinessException.class);
    }
}
