package com.campusbridge.task.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.task.dto.query.MyApplicationQuery;
import com.campusbridge.task.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.task.dto.view.TaskApplicationCandidateView;
import com.campusbridge.task.dto.view.TaskApplicationWithTask;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.entity.TaskApplication;
import java.util.List;
import java.util.UUID;

public interface TaskApplicationService {
    TaskView acceptDirect(UUID user, UUID id, int version);

    TaskApplication createApplication(
            UUID applicantId,
            UUID taskId,
            CreateTaskApplicationRequest request);

    List<TaskApplicationCandidateView> listApplications(
            UUID requesterId,
            UUID taskId);

    List<TaskApplicationWithTask> listMyApplications(UUID applicantId);

    PagedResult<TaskApplicationWithTask> applicationPage(UUID applicantId, MyApplicationQuery query);

    TaskApplication withdrawApplication(UUID applicantId, UUID applicationId);

    TaskApplication acceptApplication(
            UUID requesterId,
            UUID taskId,
            UUID applicationId, int version);
}
