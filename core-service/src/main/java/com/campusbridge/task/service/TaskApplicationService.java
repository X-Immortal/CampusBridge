package com.campusbridge.task.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.task.dto.query.MyApplicationQuery;
import com.campusbridge.task.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.task.dto.view.TaskApplicationCandidateView;
import com.campusbridge.task.dto.view.TaskApplicationWithTask;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.entity.TaskApplication;
import java.util.List;

public interface TaskApplicationService {
    TaskView acceptDirect(long user, long id, int version);

    TaskApplication createApplication(
            Long applicantId,
            Long taskId,
            CreateTaskApplicationRequest request);

    List<TaskApplicationCandidateView> listApplications(
            Long requesterId,
            Long taskId);

    List<TaskApplicationWithTask> listMyApplications(Long applicantId);

    PagedResult<TaskApplicationWithTask> applicationPage(long applicantId, MyApplicationQuery query);

    TaskApplication withdrawApplication(Long applicantId, Long applicationId);

    TaskApplication acceptApplication(
            Long requesterId,
            Long taskId,
            Long applicationId, int version);
}
