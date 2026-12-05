package com.campusbridge.core.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbridge.core.task.entity.TaskDispute;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface TaskDisputeMapper extends BaseMapper<TaskDispute> {
    record EvidenceFile(long fileId, long uploaderId, String note, LocalDateTime createdAt) {
    }

    @Select("SELECT * FROM task_disputes WHERE id=#{id} AND task_id=#{taskId} FOR UPDATE")
    TaskDispute lock(long taskId, long id);

    @Insert("""
            INSERT INTO task_dispute_files(dispute_id,uploader_id,file_id,note)
            VALUES(#{id},#{user},#{file},#{note})
            """)
    int addFile(long id, long user, long file, String note);

    @Select("SELECT file_id,uploader_id,note,created_at FROM task_dispute_files"
            + " WHERE dispute_id=#{id} ORDER BY file_id")
    List<EvidenceFile> files(long id);

    @Select("""
            SELECT EXISTS(SELECT 1 FROM task_dispute_files df JOIN task_disputes d ON d.id=df.dispute_id
              JOIN task_fulfillments f ON f.id=d.fulfillment_id
              WHERE d.id=#{id} AND df.file_id=#{file} AND
            """ + TaskFulfillmentMapper.READABLE_BY_VIEWER + ")")
    boolean readableFile(long id, long file, long viewer, boolean admin);

    @Update("UPDATE task_disputes SET handler_id=#{user} WHERE id=#{id} AND status='OPEN' AND handler_id IS NULL")
    int claim(long id, long user);
}
