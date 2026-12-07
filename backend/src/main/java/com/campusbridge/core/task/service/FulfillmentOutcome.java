package com.campusbridge.core.task.service;

import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.entity.TaskFulfillment;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import com.campusbridge.core.task.enums.FulfillmentEventType;
import java.time.LocalDateTime;

public interface FulfillmentOutcome {
    default void finish(Task task, TaskFulfillment attempt, FulfillmentStatus next, boolean rewardRequester,
                        Long actor, FulfillmentEventType event) {
        finish(task, attempt, next, rewardRequester, actor, event, LocalDateTime.now());
    }

    void finish(Task task, TaskFulfillment attempt, FulfillmentStatus next, boolean rewardRequester,
                Long actor, FulfillmentEventType event, LocalDateTime now);
}
