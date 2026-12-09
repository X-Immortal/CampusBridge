package com.campusbridge.common.error;

public class LoginRateLimitException extends RateLimitException {
    public LoginRateLimitException(long retryAfterSeconds) {
        super(ErrorCode.LOGIN_RATE_LIMITED, retryAfterSeconds);
    }
}
