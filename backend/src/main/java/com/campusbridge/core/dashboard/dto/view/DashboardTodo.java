package com.campusbridge.core.dashboard.dto.view;

import com.campusbridge.core.dashboard.enums.DashboardTodoType;

public record DashboardTodo(
        DashboardTodoType type,
        String label,
        Long count,
        String route) {
}
