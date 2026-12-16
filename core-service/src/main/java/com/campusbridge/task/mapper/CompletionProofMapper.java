package com.campusbridge.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbridge.task.entity.CompletionProof;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CompletionProofMapper extends BaseMapper<CompletionProof> {

    @Select("""
            SELECT * FROM completion_proofs
            WHERE task_id=#{taskId} AND rejected_at IS NULL
            ORDER BY submitted_at DESC, id DESC LIMIT 1 FOR UPDATE
            """)
    CompletionProof lockPending(long taskId);

    @Update("""
            UPDATE completion_proofs SET reject_reason=#{reason},rejected_at=#{now}
            WHERE id=#{proofId} AND task_id=#{taskId} AND rejected_at IS NULL
            """)
    int reject(long taskId, long proofId, String reason, LocalDateTime now);

    @Select("SELECT COUNT(*) FROM completion_proofs WHERE task_id=#{taskId} AND rejected_at IS NOT NULL")
    int rejectedCount(long taskId);

    List<CompletionProof> selectForTask(Long taskId);
}
