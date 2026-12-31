package com.campusbridge.task.dto.view;

import com.campusbridge.task.enums.TaskStatus;
import org.jspecify.annotations.Nullable;

public record TaskParticipants(long id, long requesterId, @Nullable Long providerId, TaskStatus status) {
}
