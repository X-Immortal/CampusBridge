package com.campusbridge.common.error;

import lombok.Getter;

@Getter
public class FieldValidationException extends BusinessException {
    private final String field;

    public FieldValidationException(String field, String message) {
        super(ErrorCode.VALIDATION_FAILED, message);
        this.field = field;
    }
}
