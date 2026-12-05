package com.campusbridge.core.task.mapper;

import com.campusbridge.core.task.dto.view.TaskApplicationCandidateView;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TaskWorkflowMapper {
    List<Long> due(long after, LocalDateTime now, LocalDateTime pendingBefore);

    List<TaskApplicationCandidateView> candidates(long taskId);

    LocalDateTime reminder(long taskId, Long fid, TaskHistoryEventType event);
}
