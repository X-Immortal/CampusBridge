package com.campusbridge.core.moderation.service;

import com.campusbridge.core.community.dto.request.CreatePostRequest;
import com.campusbridge.core.task.dto.request.CreateTaskRequest;
import com.campusbridge.core.community.dto.request.UpdatePostRequest;
import com.campusbridge.core.task.dto.request.UpdateTaskRequest;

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
