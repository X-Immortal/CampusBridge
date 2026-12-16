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
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TaskApplicationMapper extends BaseMapper<TaskApplication> {

    boolean hasCandidates(long taskId, LocalDateTime now);

    @Select("SELECT * FROM task_applications WHERE task_id=#{taskId} AND status='PENDING' ORDER BY id FOR UPDATE")
    List<TaskApplication> lockPending(long taskId);

    Page<TaskApplicationWithTask> selectApplicationPage(
            Page<TaskApplicationWithTask> page, long applicantId, MyApplicationQuery query);

    List<TaskApplicationWithTask> selectMyApplications(@Param("applicantId") long applicantId);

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
