package com.campusbridge.task.service;

import com.campusbridge.task.dto.view.BreachCounts;
import com.campusbridge.task.dto.view.CompletionCounts;
import com.campusbridge.task.dto.view.TaskParticipants;
import com.campusbridge.task.dto.view.TaskRecordView;
import java.util.Map;
import java.util.Set;

public interface TaskReadService {
    TaskRecordView readRecord(long taskId, long viewer);
    TaskRecordView visibleRecord(long taskId, Long viewer);
    TaskParticipants participants(long taskId, long viewer);
    Map<Long, CompletionCounts> completions(Set<Long> userIds);

    BreachCounts breaches(long userId);
}
