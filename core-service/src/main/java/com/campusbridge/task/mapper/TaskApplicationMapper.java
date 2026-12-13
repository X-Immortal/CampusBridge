package com.campusbridge.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.task.dto.query.MyApplicationQuery;
import com.campusbridge.task.dto.view.TaskApplicationWithTask;
import com.campusbridge.task.entity.TaskApplication;
import com.campusbridge.task.enums.ApplicationStatus;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface TaskApplicationMapper extends BaseMapper<TaskApplication> {

    @Update("""
            UPDATE task_applications SET status='PENDING',message=#{message},created_at=#{now},handled_at=NULL
            WHERE id=#{id} AND status=#{previous}
            """)
    int resubmit(long id, ApplicationStatus previous, String message, LocalDateTime now);

    default TaskApplication selectByTaskIdAndApplicantId(
            Long taskId,
            Long applicantId) {
        return selectOne(Wrappers.<TaskApplication>lambdaQuery()
                .eq(TaskApplication::getTaskId, taskId).eq(TaskApplication::getApplicantId, applicantId));
    }

    default List<TaskApplication> selectByTaskId(Long taskId) {
        return selectList(Wrappers.<TaskApplication>lambdaQuery().eq(TaskApplication::getTaskId, taskId)
                .orderByDesc(TaskApplication::getCreatedAt, TaskApplication::getId));
    }

    Page<TaskApplicationWithTask> selectApplicationPage(
            Page<TaskApplicationWithTask> page, long applicantId, MyApplicationQuery query);

    List<TaskApplicationWithTask> selectMyApplications(@Param("applicantId") long applicantId);

    @Update("""
            UPDATE task_applications SET status='CANCELLED', handled_at=CURRENT_TIMESTAMP
            WHERE task_id=#{taskId} AND status='PENDING'
            """)
    int cancelPending(long taskId);

    default int updateStatusById(Long id, ApplicationStatus fromStatus, ApplicationStatus toStatus,
            LocalDateTime handledAt) {
        return update(null, Wrappers.<TaskApplication>lambdaUpdate()
                .set(TaskApplication::getStatus, toStatus)
                .set(TaskApplication::getHandledAt, handledAt)
                .eq(TaskApplication::getId, id)
                .eq(TaskApplication::getStatus, fromStatus));
    }

    List<TaskCategory> selectPreferredCategories(
            @Param("userId") Long userId,
            @Param("limit") int limit);

    List<RewardType> selectPreferredRewardTypes(
            @Param("userId") Long userId,
            @Param("limit") int limit);
}
