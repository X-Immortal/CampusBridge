package com.campusbridge.core.task.service;

import com.campusbridge.core.task.dto.view.FulfillmentParticipants;
import com.campusbridge.core.task.dto.view.FulfillmentView;
import java.util.List;

public interface TaskFulfillmentReadService {
    FulfillmentParticipants participants(long taskId, Long fulfillmentId);

    List<FulfillmentView> readable(long taskId, long viewer);

    List<Long> forReviews(long taskId, long viewer);
}
