package com.campusbridge.task.dto.view;

import java.util.UUID;

public record CompletionCounts(UUID userId, long requester, long provider) {
}
