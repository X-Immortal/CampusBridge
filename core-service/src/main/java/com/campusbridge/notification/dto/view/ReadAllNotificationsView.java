package com.campusbridge.notification.dto.view;

import java.util.List;
import java.util.UUID;

public record ReadAllNotificationsView(int updatedCount, List<UUID> updatedIds) {
}
