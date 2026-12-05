package com.campusbridge.core.task.service.impl;

import com.campusbridge.core.task.service.TaskFulfillmentReadService;
import com.campusbridge.core.account.service.AccountReadService;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.task.dto.view.FulfillmentParticipants;
import com.campusbridge.core.task.dto.view.FulfillmentView;
import com.campusbridge.core.task.mapper.TaskFulfillmentMapper;
import com.campusbridge.core.task.mapper.TaskMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TaskFulfillmentReadServiceImpl implements TaskFulfillmentReadService {
    private final TaskMapper tasks;
    private final TaskFulfillmentMapper fulfillments;
    private final AccountReadService accounts;

    @Override
    public FulfillmentParticipants participants(long taskId, Long fulfillmentId) {
        return fulfillments.participants(taskId, fulfillmentId);
    }

    @Override
    public List<FulfillmentView> readable(long taskId, long viewer) {
        return fulfillments.listReadable(taskId, viewer, accounts.isAdmin(viewer));
    }

    @Override
    public List<Long> forReviews(long taskId, long viewer) {
        var task = tasks.selectById(taskId);
        if (task == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        var readable = readable(taskId, viewer);
        if (readable.isEmpty() && task.getRequesterId() != viewer) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return readable.stream().map(FulfillmentView::id).toList();
    }
}
