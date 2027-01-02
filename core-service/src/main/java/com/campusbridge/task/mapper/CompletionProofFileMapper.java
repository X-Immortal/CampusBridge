package com.campusbridge.task.mapper;

import java.util.UUID;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;

@Mapper
public interface CompletionProofFileMapper {
    boolean canRead(UUID taskId, UUID proofId, UUID fileId, UUID viewer, boolean admin);

    @Insert("INSERT INTO completion_proof_files (proof_id, file_id, sort_order) "
            + "VALUES (#{proofId}, #{fileId}, #{sortOrder})")
    int insert(UUID proofId, UUID fileId, int sortOrder);

    List<ProofFile> selectForProofs(List<UUID> proofIds);

    record ProofFile(UUID proofId, UUID fileId) {
    }
}
