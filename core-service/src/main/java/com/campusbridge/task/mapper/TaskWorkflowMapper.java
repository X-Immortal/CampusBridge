package com.campusbridge.task.mapper;

import com.campusbridge.task.dto.view.TaskApplicationCandidateView;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TaskWorkflowMapper {
    record Due(UUID id, int termsVersion, UUID negotiationId, UUID proofId, LocalDateTime submittedAt) {
    }

    List<Due> due(UUID after, LocalDateTime now);

    List<TaskApplicationCandidateView.Row> candidates(UUID taskId);
}
