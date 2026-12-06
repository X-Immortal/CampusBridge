package com.campusbridge.core.task.service;

import com.campusbridge.core.task.dto.view.TaskDetailView;
import com.campusbridge.core.task.dto.view.FulfillmentRecordView;

public interface TaskDetailService {
    TaskDetailView getTaskDetail(Long taskId, Long viewer, Long fulfillmentId);

    FulfillmentRecordView readFulfillmentRecord(long taskId, long viewer, long fulfillmentId);
}
