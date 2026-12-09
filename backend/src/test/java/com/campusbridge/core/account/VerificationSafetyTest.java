package com.campusbridge.core.account;

import com.campusbridge.core.common.ApiPaths;
import com.campusbridge.core.account.entity.CampusVerification;
import com.campusbridge.core.account.enums.VerificationStatus;
import com.campusbridge.core.account.mapper.CampusVerificationMapper;
import com.campusbridge.core.account.security.IdentityCipher;
import com.campusbridge.core.account.service.impl.VerificationServiceImpl;
import com.campusbridge.core.common.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class VerificationSafetyTest {
    @Test
    void encryptedValuesUseUniqueNoncesAndStableBlindIndexes() {
        var cipher = new IdentityCipher("test");
        String first = cipher.encrypt("01234567");
        assertThat(first).isNotEqualTo(cipher.encrypt("01234567"));
        assertThat(cipher.decrypt(first)).isEqualTo("01234567");
        assertThat(cipher.index("01234567")).hasSize(64).isEqualTo(cipher.index("01234567"));
    }

    @Test
    void failedConditionalUpdateDoesNotGrantRewards() {
        var rows = mock(CampusVerificationMapper.class);
        var events = mock(ApplicationEventPublisher.class);
        var service = new VerificationServiceImpl(rows, null, null, new IdentityCipher("test"), events,
                new ApiPaths("/api/v1"));
        var row = new CampusVerification();
        row.setId(3L);
        row.setUserId(7L);
        row.setStatus(VerificationStatus.PENDING);
        when(rows.selectById(3L)).thenReturn(row);
        assertThatThrownBy(() -> service.review(1L, 3L, true, null)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(events);
    }
}
