package com.campusbridge.core.task.service.impl;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.task.dto.view.TaskDetailView;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.entity.CompletionProof;
import com.campusbridge.core.task.mapper.CompletionProofMapper;
import com.campusbridge.core.review.mapper.ReviewMapper;
import com.campusbridge.core.task.mapper.TaskHistoryMapper;
import com.campusbridge.core.task.service.TaskDetailService;
import com.campusbridge.core.task.service.TaskService;
import com.campusbridge.core.file.dto.FileView;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.task.mapper.CompletionProofFileMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TaskDetailServiceImpl implements TaskDetailService {

    private final TaskService taskService;
    private final CompletionProofMapper completionProofMapper;
    private final FileService fileService;
    private final CompletionProofFileMapper completionProofFileMapper;
    private final TaskHistoryMapper taskHistoryMapper;
    private final ReviewMapper reviewMapper;

    @Override
    public TaskDetailView getTaskDetail(Long taskId, Long currentUserId) {
        if (taskId == null) {
            throw new BusinessException(
                    ErrorCode.COMMON_001_VALIDATION_ERROR,
                    "taskId must not be null");
        }

        TaskView task = taskService.getTaskDetail(taskId, currentUserId);

        if (!isParticipant(task, currentUserId)) {
            return new TaskDetailView(
                    task,
                    Collections.emptyList(),
                    null,
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList());
        }

        CompletionProof proof = completionProofMapper.selectByTaskId(taskId);
        List<FileView> attachments = proof == null
                ? Collections.emptyList()
                : completionProofFileMapper.selectFileIds(proof.getId()).stream()
                        .map(id -> fileService.view(id, "/api/v1/tasks/" + taskId + "/completion/"
                                + proof.getId() + "/images/" + id)).toList();

        return new TaskDetailView(
                task,
                Collections.emptyList(),
                proof,
                attachments,
                taskHistoryMapper.selectByTaskId(taskId),
                reviewMapper.selectByTaskId(taskId));
    }

    private boolean isParticipant(TaskView task, Long currentUserId) {
        if (currentUserId == null) {
            return false;
        }
        return currentUserId.equals(task.getRequesterId())
                || currentUserId.equals(task.getProviderId());
    }
}
