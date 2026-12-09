package com.campusbridge.account.session;

public record RefreshSessionKey(long userId, String sid, String digest) {
}
