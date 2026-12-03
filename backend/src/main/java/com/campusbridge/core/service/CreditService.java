package com.campusbridge.core.service;

import com.campusbridge.core.enums.CreditSourceType;
import com.campusbridge.core.entity.Task;

public interface CreditService {
    void awardTaskReward(Task task);

    void adjustCredit(
            Long userId,
            int changeValue,
            String reason,
            CreditSourceType sourceType,
            Long sourceId);
}
