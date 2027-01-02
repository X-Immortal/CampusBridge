package com.campusbridge.task.dto.view;

import com.campusbridge.task.enums.TaskStatus;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record TaskParticipants(UUID id, UUID requesterId, @Nullable UUID providerId, TaskStatus status) {
}
