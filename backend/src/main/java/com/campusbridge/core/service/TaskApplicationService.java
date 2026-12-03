package com.campusbridge.core.service;

import com.campusbridge.core.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.core.dto.view.MyTaskApplicationView;
import com.campusbridge.core.dto.view.TaskApplicationCandidateView;
import com.campusbridge.core.entity.TaskApplication;

import java.util.List;

public interface TaskApplicationService {
    TaskApplication createApplication(
            Long applicantId,
            Long taskId,
            CreateTaskApplicationRequest request);

    List<TaskApplicationCandidateView> listApplications(
            Long requesterId,
            Long taskId);

    List<MyTaskApplicationView> listMyApplications(Long applicantId);

    TaskApplication withdrawApplication(Long applicantId, Long applicationId);

    TaskApplication acceptApplication(
            Long requesterId,
            Long taskId,
            Long applicationId);
}
