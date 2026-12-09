package com.campusbridge.common.error;

import lombok.Getter;

@Getter
public class RateLimitException extends BusinessException {
    private final long retryAfterSeconds;

    public RateLimitException(ErrorCode code, long retryAfterSeconds) {
        super(code);
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
