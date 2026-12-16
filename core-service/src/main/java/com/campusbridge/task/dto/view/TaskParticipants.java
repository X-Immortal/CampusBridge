package com.campusbridge.task.dto.view;

import com.campusbridge.task.enums.TaskStatus;

public record TaskParticipants(long id, long requesterId, Long providerId, TaskStatus status) {
}
