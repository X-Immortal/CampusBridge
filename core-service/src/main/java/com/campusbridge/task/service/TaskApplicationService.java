package com.campusbridge.task.service;

import com.campusbridge.task.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.task.dto.view.TaskApplicationWithTask;
import com.campusbridge.task.dto.view.TaskApplicationCandidateView;
import com.campusbridge.task.entity.TaskApplication;
import com.campusbridge.task.entity.TaskFulfillment;

import java.util.List;

public interface TaskApplicationService {
    TaskFulfillment acceptDirect(long user, long id);

    TaskApplication createApplication(
            Long applicantId,
            Long taskId,
            CreateTaskApplicationRequest request);

    List<TaskApplicationCandidateView> listApplications(
            Long requesterId,
            Long taskId);

    List<TaskApplicationWithTask> listMyApplications(Long applicantId);

    TaskApplication withdrawApplication(Long applicantId, Long applicationId);

    TaskApplication acceptApplication(
            Long requesterId,
            Long taskId,
            Long applicationId);
}
