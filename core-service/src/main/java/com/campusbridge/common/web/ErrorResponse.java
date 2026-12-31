package com.campusbridge.common.web;

import com.campusbridge.common.error.ErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "接口错误响应")
public class ErrorResponse {
    private ErrorCode code;
    private String message;
    private List<ValidationError> errors;
    private ResponseMeta meta;

    public static ErrorResponse of(ErrorCode errorCode, String message, @Nullable List<ValidationError> errors) {
        ResponseMeta meta = ResponseMeta.current();
        return new ErrorResponse(errorCode, message, errors == null ? List.of() : List.copyOf(errors), meta);
    }
}
