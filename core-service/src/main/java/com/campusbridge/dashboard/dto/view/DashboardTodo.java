package com.campusbridge.dashboard.dto.view;

import com.campusbridge.dashboard.enums.DashboardTodoType;

public record DashboardTodo(
        DashboardTodoType type,
        String label,
        Long count,
        String route) {
}
