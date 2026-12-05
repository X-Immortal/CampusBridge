package com.campusbridge.core.file.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbridge.core.file.entity.StoredFile;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FileMapper extends BaseMapper<StoredFile> {
    String UNREFERENCED = """
            NOT EXISTS (SELECT 1 FROM user_profiles WHERE avatar_file_id=files.id)
            AND NOT EXISTS (SELECT 1 FROM campus_verifications WHERE evidence_file_id=files.id)
            AND NOT EXISTS (SELECT 1 FROM completion_proof_files WHERE file_id=files.id)
            AND NOT EXISTS (SELECT 1 FROM task_dispute_files WHERE file_id=files.id)
            AND NOT EXISTS (SELECT 1 FROM post_files WHERE file_id=files.id)
            AND NOT EXISTS (SELECT 1 FROM messages WHERE file_id=files.id)
            AND NOT EXISTS (SELECT 1 FROM reports WHERE files.id MEMBER OF(evidence_file_ids))
            AND NOT EXISTS (SELECT 1 FROM content_review_tickets WHERE files.id MEMBER OF(file_ids))
            """;

    @Select("SELECT id FROM files WHERE id>#{after} AND created_at < NOW() - INTERVAL 24 HOUR AND "
            + UNREFERENCED + " ORDER BY id LIMIT 100")
    List<Long> expiredOrphans(long after);

    @Select("SELECT relative_path FROM files WHERE id=#{id} FOR UPDATE")
    String lockPath(long id);

    @Delete("DELETE FROM files WHERE id=#{id} AND " + UNREFERENCED)
    int deleteUnreferenced(long id);

    @Select("SELECT COUNT(*) FROM files WHERE relative_path=#{path}")
    int countPath(String path);
}
