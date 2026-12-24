package com.campusbridge.support;

import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

public final class BusinessAssertions {
    private BusinessAssertions() {
    }

    public static void assertRejected(ErrorCode expected, Runnable action) {
        assertThatExceptionOfType(BusinessException.class).isThrownBy(action::run)
                .extracting(BusinessException::getErrorCode).isEqualTo(expected);
    }
}
