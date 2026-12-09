package com.campusbridge.task.service;

import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskFulfillment;
import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.enums.FulfillmentEventType;
import java.time.LocalDateTime;

public interface FulfillmentOutcome {
    default void finish(Task task, TaskFulfillment attempt, FulfillmentStatus next, boolean rewardRequester,
                        Long actor, FulfillmentEventType event) {
        finish(task, attempt, next, rewardRequester, actor, event, LocalDateTime.now());
    }

    void finish(Task task, TaskFulfillment attempt, FulfillmentStatus next, boolean rewardRequester,
                Long actor, FulfillmentEventType event, LocalDateTime now);
}
