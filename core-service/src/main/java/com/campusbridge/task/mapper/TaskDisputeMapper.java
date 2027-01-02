package com.campusbridge.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.task.entity.TaskDispute;
import com.campusbridge.task.enums.DisputeStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface TaskDisputeMapper extends BaseMapper<TaskDispute> {
    default TaskDispute selectForTask(UUID taskId) {
        return selectOne(Wrappers.<TaskDispute>lambdaQuery().eq(TaskDispute::getTaskId, taskId));
    }

    record EvidenceFile(UUID fileId, UUID uploaderId, String note, LocalDateTime createdAt) {
    }

    @Select("SELECT * FROM task_disputes WHERE id=#{id} AND task_id=#{taskId} FOR UPDATE")
    TaskDispute lock(UUID taskId, UUID id);

    @Insert("""
            INSERT INTO task_dispute_files(dispute_id,uploader_id,file_id,note,created_at)
            VALUES(#{id},#{user},#{file},#{note},#{now})
            """)
    int addFile(UUID id, UUID user, UUID file, String note, LocalDateTime now);

    @Select("SELECT file_id,uploader_id,note,created_at FROM task_dispute_files"
            + " WHERE dispute_id=#{id} ORDER BY created_at, file_id")
    List<EvidenceFile> files(UUID id);

    boolean readableFile(UUID id, UUID file, UUID viewer, boolean admin);

    default int resolveOpen(TaskDispute dispute) {
        return update(dispute, Wrappers.<TaskDispute>lambdaUpdate().eq(TaskDispute::getId, dispute.getId())
                .eq(TaskDispute::getStatus, DisputeStatus.OPEN));
    }

    default Page<TaskDispute> listByStatus(Page<TaskDispute> page, DisputeStatus status) {
        return selectPage(page, Wrappers.<TaskDispute>lambdaQuery()
                .select(TaskDispute::getId, TaskDispute::getTaskId, TaskDispute::getStatus,
                        TaskDispute::getHandlerId, TaskDispute::getCreatedAt, TaskDispute::getHandledAt)
                .eq(status != null, TaskDispute::getStatus, status)
                        .orderByDesc(TaskDispute::getCreatedAt, TaskDispute::getId));
    }

    @Update("UPDATE task_disputes SET handler_id=#{user} WHERE id=#{id} AND status='OPEN' AND handler_id IS NULL")
    int claim(UUID id, UUID user);
}
