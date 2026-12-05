package com.campusbridge.core.task.spi;

import com.campusbridge.core.account.security.CurrentCaller;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.event.ContentReviewWithdrawn;
import com.campusbridge.core.common.spi.ContentTarget;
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
import com.campusbridge.core.task.service.TaskWorkflow;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class TaskReportHandler implements ReportTargetHandler {
    private final TaskMapper tasks;
    private final TaskWorkflow workflow;
    private final EscrowService escrow;
    private final ApplicationEventPublisher events;

    @Override
    public ReportTarget targetType() {
        return ReportTarget.TASK;
    }

    @Override
    public Evidence snapshot(long targetId, long reporterId) {
        var task = tasks.selectVisibleDetail(targetId, reporterId, CurrentCaller.isAdmin(reporterId));
        if (task == null || !task.status().isReportable()) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        if (task.requesterId() == reporterId) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "不能举报自己发布的任务");
        }
        var fields = new LinkedHashMap<String, Object>();
        fields.put("taskId", targetId);
        fields.put("status", task.status());
        fields.put("title", task.title());
        fields.put("description", task.description());
        fields.put("campus", task.campus());
        fields.put("location", task.location());
        fields.put("deliveryLocation", task.deliveryLocation());
        fields.put("completionStandard", task.completionStandard());
        fields.put("rewardDescription", task.rewardDescription());
        fields.values().removeIf(java.util.Objects::isNull);
        return new Evidence(task.requesterId(), fields, List.of());
    }

    @Override
    @Transactional
    public void punish(long targetId, long adminId, String reason) {
        Task task = workflow.lock(targetId);
        TaskStatus previous = task.getStatus();
        if (!previous.isCancellable()) {
            return;
        }
        task.setStatus(TaskStatus.CANCELLED);
        workflow.save(task, previous);
        if (previous == TaskStatus.PENDING_REVIEW) {
            events.publishEvent(new ContentReviewWithdrawn(ContentTarget.TASK, targetId, task.getRequesterId()));
        }
        if (task.getRewardType() == RewardType.POINTS) {
            escrow.refund(targetId);
        }
        workflow.record(task, null, previous, task.getStatus(), adminId, TaskHistoryEventType.REPORT_TAKEDOWN, reason);
    }
}
