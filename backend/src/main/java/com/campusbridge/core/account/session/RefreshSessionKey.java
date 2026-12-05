package com.campusbridge.core.account.session;

public record RefreshSessionKey(long userId, String sid, String digest) {
}
