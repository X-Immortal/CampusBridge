package com.campusbridge.task.mapper;

import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.task.dto.view.TaskApplicationCandidateView;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TaskWorkflowMapper {
    String noticeSubject(RelatedType type, long id, Long actor);

    List<Long> due(long after, LocalDateTime now, LocalDateTime pendingBefore);

    List<TaskApplicationCandidateView.Row> candidates(long taskId);
}
