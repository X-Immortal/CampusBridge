package com.campusbridge.core.task.service.impl;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.task.dto.view.CompletionProofView;
import com.campusbridge.core.task.dto.view.CompletionSubmissionView;
import com.campusbridge.core.task.dto.view.TaskHistoryView;
import com.campusbridge.core.task.dto.view.FulfillmentView;
import com.campusbridge.core.task.dto.view.FulfillmentRecordView;
import com.campusbridge.core.task.dto.view.TaskDetailView;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.mapper.CompletionProofFileMapper;
import com.campusbridge.core.task.mapper.CompletionProofMapper;
import com.campusbridge.core.task.service.TaskFulfillmentReadService;
import com.campusbridge.core.task.mapper.TaskHistoryMapper;
import com.campusbridge.core.task.service.TaskDetailService;
import com.campusbridge.core.task.service.TaskService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TaskDetailServiceImpl implements TaskDetailService {

    private final TaskService taskService;
    private final CompletionProofMapper completionProofMapper;
    private final FileService fileService;
    private final CompletionProofFileMapper completionProofFileMapper;
    private final TaskHistoryMapper taskHistoryMapper;
    private final TaskFulfillmentReadService fulfillments;

    @Override
    @Transactional(readOnly = true)
    public TaskDetailView getTaskDetail(Long taskId, Long currentUserId, Long fulfillmentId) {
        if (taskId == null) {
            throw new BusinessException(
                    ErrorCode.INVALID_REQUEST,
                    "taskId must not be null");
        }

        TaskView task = taskService.getTaskDetail(taskId, currentUserId);

        List<FulfillmentView> visible = currentUserId == null
                ? List.of() : fulfillments.readable(taskId, currentUserId);
        requireReadableFulfillment(fulfillmentId, visible);
        Long selected = fulfillmentId;
        if (selected == null && !visible.isEmpty()) {
            selected = visible.get(0).id();
        }
        var record = readRecord(taskId, selected, task.requesterId().equals(currentUserId));
        var latest = record.submissions().isEmpty() ? null : record.submissions().get(0);
        return new TaskDetailView(task, latest == null ? null : latest.proof(),
                latest == null ? List.of() : latest.attachments(),
                record.history(), visible, selected, record.submissions());
    }

    @Override
    @Transactional(readOnly = true)
    public FulfillmentRecordView readFulfillmentRecord(long taskId, long viewer, long fulfillmentId) {
        var task = taskService.getTaskDetail(taskId, viewer);
        requireReadableFulfillment(fulfillmentId, fulfillments.readable(taskId, viewer));
        return readRecord(taskId, fulfillmentId, task.requesterId().equals(viewer));
    }

    private static void requireReadableFulfillment(Long fulfillmentId, List<FulfillmentView> visible) {
        if (fulfillmentId != null && visible.stream().noneMatch(row -> fulfillmentId.equals(row.id()))) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
    }

    private FulfillmentRecordView readRecord(long taskId, Long selected, boolean requester) {
        List<CompletionSubmissionView> submissions = selected == null ? List.of()
                : completionProofMapper.selectForFulfillment(selected).stream().map(proof -> {
                    var images = completionProofFileMapper.selectFileIds(proof.getId()).stream()
                            .map(id -> fileService.view(id, "/api/v1/tasks/" + taskId + "/completion/"
                                    + proof.getId() + "/images/" + id)).toList();
                    return new CompletionSubmissionView(CompletionProofView.from(proof), images);
                }).toList();
        var history = requester || selected != null ? taskHistoryMapper.selectForDetail(taskId, selected, requester)
                .stream().map(TaskHistoryView::from).toList() : List.<TaskHistoryView>of();
        return new FulfillmentRecordView(history, submissions);
    }
}
