package com.campusbridge.payment.entity;

import java.util.UUID;

public record PointAccount(UUID userId, int balance, int frozenBalance) {
}
