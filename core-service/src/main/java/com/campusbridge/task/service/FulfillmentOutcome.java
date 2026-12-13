package com.campusbridge.task.service;

import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskFulfillment;
import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.enums.FulfillmentEventType;
import java.time.LocalDateTime;

public interface FulfillmentOutcome {
    String release(Task task, TaskFulfillment row, LocalDateTime now);

    void cancelOverdue(Task task, TaskFulfillment row, LocalDateTime now);

    default void finish(Task task, TaskFulfillment attempt, FulfillmentStatus next, boolean rewardRequester,
                        Long actor, FulfillmentEventType event) {
        finish(task, attempt, next, rewardRequester, actor, event, LocalDateTime.now());
    }

    void finish(Task task, TaskFulfillment attempt, FulfillmentStatus next, boolean rewardRequester,
                Long actor, FulfillmentEventType event, LocalDateTime now);
}
