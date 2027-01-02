package com.campusbridge.account.dto.view;

import java.util.UUID;

public record VerificationCancelledView(boolean cancelled, UUID id) {
}
