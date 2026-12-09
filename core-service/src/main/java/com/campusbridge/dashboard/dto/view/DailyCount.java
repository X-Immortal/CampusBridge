package com.campusbridge.dashboard.dto.view;

import java.time.LocalDate;

public record DailyCount(
        LocalDate day,
        Long count) {
}
