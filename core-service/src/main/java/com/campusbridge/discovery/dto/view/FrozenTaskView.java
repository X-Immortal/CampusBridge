package com.campusbridge.discovery.dto.view;

import java.time.LocalDateTime;

public record FrozenTaskView(long taskId, String title, int amount, LocalDateTime createdAt) {
}
