package com.campusbridge.core.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;
import com.campusbridge.core.task.entity.CompletionProof;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface CompletionProofMapper extends BaseMapper<CompletionProof> {

    @org.apache.ibatis.annotations.Update("""
            UPDATE completion_proofs SET reject_reason=#{reason},rejected_at=CURRENT_TIMESTAMP
            WHERE fulfillment_id=#{fid} AND rejected_at IS NULL ORDER BY id DESC LIMIT 1
            """)
    int rejectLatest(long fid, String reason);

    @Select("""
            SELECT p.*, f.task_id FROM completion_proofs p
            JOIN task_fulfillments f ON f.id = p.fulfillment_id
            WHERE f.id = #{fulfillmentId} ORDER BY p.submitted_at DESC, p.id DESC
            """)
    List<CompletionProof> selectForFulfillment(Long fulfillmentId);
}
