package com.campusbridge.core.task.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface CompletionProofFileMapper {
    boolean canRead(Long taskId, Long proofId, Long fileId, Long viewer, boolean admin);

    @Insert("INSERT INTO completion_proof_files (proof_id, file_id, sort_order) "
            + "VALUES (#{proofId}, #{fileId}, #{sortOrder})")
    int insert(Long proofId, Long fileId, int sortOrder);

    @Select("SELECT file_id FROM completion_proof_files WHERE proof_id = #{proofId} ORDER BY sort_order")
    List<Long> selectFileIds(Long proofId);
}
