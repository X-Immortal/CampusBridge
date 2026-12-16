package com.campusbridge.task.mapper;

import com.campusbridge.task.dto.view.TaskApplicationCandidateView;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TaskWorkflowMapper {
    record Due(long id, int termsVersion, Long negotiationId, Long proofId, LocalDateTime submittedAt) {
    }

    List<Due> due(long after, LocalDateTime now);

    List<TaskApplicationCandidateView.Row> candidates(long taskId);
}
