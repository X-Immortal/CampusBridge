package com.campusbridge.discovery.dto.view;

import java.time.LocalDateTime;
import java.util.UUID;

public record FrozenTaskView(UUID taskId, String title, int amount, LocalDateTime createdAt) {
}
