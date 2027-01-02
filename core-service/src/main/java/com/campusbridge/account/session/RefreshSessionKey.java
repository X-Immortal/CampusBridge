package com.campusbridge.account.session;

import java.util.UUID;

public record RefreshSessionKey(UUID userId, String sid, String digest) {
}
