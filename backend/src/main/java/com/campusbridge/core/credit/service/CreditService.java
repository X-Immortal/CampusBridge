package com.campusbridge.core.credit.service;

import com.campusbridge.core.credit.enums.CreditSourceType;
import com.campusbridge.core.task.entity.Task;

public interface CreditService {
    void awardTaskReward(Task task);

    void adjustCredit(
            Long userId,
            int changeValue,
            String reason,
            CreditSourceType sourceType,
            Long sourceId);
}
