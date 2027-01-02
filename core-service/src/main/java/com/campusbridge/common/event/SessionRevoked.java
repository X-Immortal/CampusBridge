package com.campusbridge.common.event;

import java.util.UUID;

public record SessionRevoked(UUID userId, String sid) {
}
