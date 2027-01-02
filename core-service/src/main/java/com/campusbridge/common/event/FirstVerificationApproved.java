package com.campusbridge.common.event;

import java.util.UUID;

public record FirstVerificationApproved(UUID userId, UUID verificationId) {
}
