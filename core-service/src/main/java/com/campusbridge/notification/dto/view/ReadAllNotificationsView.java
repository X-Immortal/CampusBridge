package com.campusbridge.notification.dto.view;

import java.util.List;

public record ReadAllNotificationsView(int updatedCount, List<Long> updatedIds) {
}
