package com.campusbridge.core.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbridge.core.task.entity.CompletionProof;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CompletionProofMapper extends BaseMapper<CompletionProof> {

    @Update("""
            UPDATE completion_proofs SET reject_reason=#{reason},rejected_at=CURRENT_TIMESTAMP
            WHERE fulfillment_id=#{fid} AND rejected_at IS NULL ORDER BY id DESC LIMIT 1
            """)
    int rejectLatest(long fid, String reason);

    List<CompletionProof> selectForFulfillment(Long fulfillmentId);
}
