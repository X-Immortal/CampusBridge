package com.campusbridge.core.task.service;

import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.task.dto.view.FulfillmentDetailView;
import com.campusbridge.core.task.dto.view.FulfillmentParticipants;
import com.campusbridge.core.task.dto.view.FulfillmentRecordView;
import com.campusbridge.core.task.dto.view.FulfillmentView;
import com.campusbridge.core.task.dto.view.MyFulfillmentView;
import com.campusbridge.core.task.enums.FulfillmentRole;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import java.util.List;

public interface TaskFulfillmentReadService {
    PagedResult<MyFulfillmentView> mine(long viewer, FulfillmentRole role, FulfillmentStatus status, PageQuery query);

    List<FulfillmentView> readable(long taskId, long viewer);

    FulfillmentDetailView detail(long fulfillmentId, long viewer);

    FulfillmentRecordView readRecord(long fulfillmentId, long viewer);

    FulfillmentParticipants participants(long taskId, Long fulfillmentId);

    List<Long> forReviews(long taskId, long viewer, Long fulfillmentId);
}
