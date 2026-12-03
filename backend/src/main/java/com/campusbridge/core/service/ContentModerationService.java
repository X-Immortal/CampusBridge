package com.campusbridge.core.service;

import com.campusbridge.core.dto.request.CreatePostRequest;
import com.campusbridge.core.dto.request.CreateTaskRequest;
import com.campusbridge.core.dto.request.UpdatePostRequest;
import com.campusbridge.core.dto.request.UpdateTaskRequest;

public interface ContentModerationService {
    void assertPostPublishAllowed(
            Long operatorId,
            CreatePostRequest request);

    void assertPostUpdateAllowed(Long operatorId, UpdatePostRequest request);

    void assertTaskPublishAllowed(
            Long operatorId,
            CreateTaskRequest request);

    void assertTaskUpdateAllowed(
            Long operatorId,
            UpdateTaskRequest request,
            String sensitiveReason);
}
