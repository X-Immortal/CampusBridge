package com.campusbridge.core.task.service;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.common.spi.ReportTargetHandler;
import com.campusbridge.core.payment.service.EscrowService;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.mapper.TaskMapper;
import java.util.LinkedHashMap;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TaskReportHandler implements ReportTargetHandler {
    private final TaskMapper tasks;
    private final TaskWorkflow workflow;
    private final EscrowService escrow;

    @Override
    public ReportTarget targetType() {
        return ReportTarget.TASK;
    }

    @Override
    public Evidence snapshot(long targetId, long reporterId) {
        var task = tasks.selectVisibleDetail(targetId, reporterId);
        if (task == null) {
            throw new BusinessException(ErrorCode.TASK_001_NOT_FOUND);
        }
        var fields = new LinkedHashMap<String, Object>();
        fields.put("taskId", targetId);
        fields.put("status", task.getStatus());
        fields.put("title", task.getTitle());
        fields.put("description", task.getDescription());
        fields.put("campus", task.getCampus());
        fields.put("location", task.getLocation());
        fields.put("deliveryLocation", task.getDeliveryLocation());
        fields.put("completionStandard", task.getCompletionStandard());
        fields.put("rewardDescription", task.getRewardDescription());
        fields.values().removeIf(java.util.Objects::isNull);
        return new Evidence(task.getRequesterId(), fields, List.of());
    }

    @Override
    @Transactional
    public void punish(long targetId, long adminId, String reason) {
        Task task = workflow.lock(targetId);
        if (task.getStatus() == TaskStatus.OPEN) {
            task.setStatus(TaskStatus.CANCELLED);
            workflow.save(task, TaskStatus.OPEN);
            if (task.getRewardType() == RewardType.POINTS) {
                escrow.refund(targetId);
            }
            workflow.record(task, null, TaskStatus.OPEN, task.getStatus(), adminId,
                    TaskHistoryEventType.REPORT_TAKEDOWN, null);
        }
    }
}
