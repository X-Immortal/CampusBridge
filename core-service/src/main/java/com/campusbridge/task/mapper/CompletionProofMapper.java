package com.campusbridge.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbridge.task.entity.CompletionProof;
import java.util.List;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CompletionProofMapper extends BaseMapper<CompletionProof> {

    @Select("""
            SELECT id FROM completion_proofs
            WHERE fulfillment_id=#{fid} AND rejected_at IS NULL
            ORDER BY submitted_at DESC, id DESC LIMIT 1 FOR UPDATE
            """)
    Long lockPendingId(long fid);

    @Update("""
            UPDATE completion_proofs SET reject_reason=#{reason},rejected_at=#{now}
            WHERE id=#{proofId} AND fulfillment_id=#{fid} AND rejected_at IS NULL
            """)
    int reject(long fid, long proofId, String reason, LocalDateTime now);

    @Select("SELECT COUNT(*) FROM completion_proofs WHERE fulfillment_id=#{fid} AND rejected_at IS NOT NULL")
    int rejectedCount(long fid);

    List<CompletionProof> selectForFulfillment(Long fulfillmentId);
}
