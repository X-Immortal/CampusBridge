package com.campusbridge.core.common;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.ErrorResponse;
import com.campusbridge.core.common.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

class BE11GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleBusinessExceptionReturnsConfiguredStatusAndCode() {
        BusinessException exception = new BusinessException(
                ErrorCode.TASK_STATE_CONFLICT);

        ResponseEntity<ErrorResponse> response =
                handler.handleBusinessException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode())
                .isEqualTo(ErrorCode.TASK_STATE_CONFLICT);
    }

    @Test
    void handleUnexpectedExceptionReturnsInternalErrorCode() {
        ResponseEntity<ErrorResponse> response =
                handler.handleUnexpectedException(new RuntimeException("boom"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode())
                .isEqualTo(ErrorCode.INTERNAL_ERROR);
    }
}
