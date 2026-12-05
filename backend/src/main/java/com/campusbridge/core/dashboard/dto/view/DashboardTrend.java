package com.campusbridge.core.dashboard.dto.view;

import java.util.List;

public record DashboardTrend(
        List<String> days,
        List<Long> newUsers,
        List<Long> newTasks,
        List<Long> newPosts) {
}
