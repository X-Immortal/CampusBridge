package com.campusbridge.task.service;

import com.campusbridge.task.dto.view.BreachCounts;
import com.campusbridge.task.dto.view.CompletionCounts;
import com.campusbridge.task.dto.view.TaskParticipants;
import com.campusbridge.task.dto.view.TaskRecordView;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public interface TaskReadService {
    TaskRecordView readRecord(UUID taskId, UUID viewer);
    TaskRecordView visibleRecord(UUID taskId, UUID viewer);
    TaskParticipants participants(UUID taskId, UUID viewer);
    Map<UUID, CompletionCounts> completions(Set<UUID> userIds);

    BreachCounts breaches(UUID userId);
}
