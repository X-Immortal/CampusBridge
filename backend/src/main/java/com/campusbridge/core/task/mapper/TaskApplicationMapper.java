package com.campusbridge.core.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.core.task.entity.TaskApplication;
import com.campusbridge.core.task.enums.ApplicationStatus;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface TaskApplicationMapper extends BaseMapper<TaskApplication> {

    @org.apache.ibatis.annotations.Update("""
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

    default List<TaskApplication> selectByApplicantId(Long applicantId) {
        return selectList(Wrappers.<TaskApplication>lambdaQuery().eq(TaskApplication::getApplicantId, applicantId)
                .orderByDesc(TaskApplication::getCreatedAt, TaskApplication::getId));
    }

    default int updateStatusById(Long id, ApplicationStatus fromStatus, ApplicationStatus toStatus,
            LocalDateTime handledAt) {
        return update(null, Wrappers.<TaskApplication>lambdaUpdate()
                .set(TaskApplication::getStatus, toStatus)
                .set(TaskApplication::getHandledAt, handledAt)
                .eq(TaskApplication::getId, id)
                .eq(TaskApplication::getStatus, fromStatus));
    }

    default int rejectOtherPendingByTaskId(Long taskId, Long acceptedApplicationId, LocalDateTime handledAt) {
        return update(null, Wrappers.<TaskApplication>lambdaUpdate()
                .set(TaskApplication::getStatus, ApplicationStatus.REJECTED)
                .set(TaskApplication::getHandledAt, handledAt)
                .eq(TaskApplication::getTaskId, taskId)
                .ne(TaskApplication::getId, acceptedApplicationId)
                .eq(TaskApplication::getStatus, ApplicationStatus.PENDING));
    }

    List<TaskCategory> selectPreferredCategories(
            @Param("userId") Long userId,
            @Param("limit") int limit);

    List<RewardType> selectPreferredRewardTypes(
            @Param("userId") Long userId,
            @Param("limit") int limit);
}
