package com.campusbridge.account.dto.request;

import org.jspecify.annotations.Nullable;

public record TokenLogoutRequest(@Nullable String refreshToken) {
}
