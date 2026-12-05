package com.campusbridge.core.dashboard.dto.view;

import java.time.LocalDate;

public record DailyCount(
        LocalDate day,
        Long count) {
}
