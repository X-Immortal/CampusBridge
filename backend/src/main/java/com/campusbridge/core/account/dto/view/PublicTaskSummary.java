package com.campusbridge.core.account.dto.view;

import java.time.LocalDateTime;

public record PublicTaskSummary(long id, String title, String category, String status, String rewardType,
                                LocalDateTime deadline) {
}
