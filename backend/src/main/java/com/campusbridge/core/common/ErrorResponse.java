package com.campusbridge.core.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ErrorResponse {
    private ErrorCode code;
    private String message;
    private List<ValidationError> errors;
    private ResponseMeta meta;

    public static ErrorResponse of(ErrorCode errorCode, String message, List<ValidationError> errors) {
        ResponseMeta meta = ResponseMeta.current();
        return new ErrorResponse(errorCode, message, errors == null ? List.of() : List.copyOf(errors), meta);
    }
}
