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
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TaskApplicationMapper extends BaseMapper<TaskApplication> {

    boolean hasCandidates(UUID taskId, LocalDateTime now);

    @Select("SELECT * FROM task_applications WHERE task_id=#{taskId} AND status='PENDING' ORDER BY id FOR UPDATE")
    List<TaskApplication> lockPending(UUID taskId);

    Page<TaskApplicationWithTask> selectApplicationPage(
            Page<TaskApplicationWithTask> page, UUID applicantId, MyApplicationQuery query);

    List<TaskApplicationWithTask> selectMyApplications(@Param("applicantId") UUID applicantId);

    default int updateStatusById(UUID id, ApplicationStatus fromStatus, ApplicationStatus toStatus,
            LocalDateTime handledAt) {
        return update(null, Wrappers.<TaskApplication>lambdaUpdate()
                .set(TaskApplication::getStatus, toStatus)
                .set(TaskApplication::getHandledAt, handledAt)
                .eq(TaskApplication::getId, id)
                .eq(TaskApplication::getStatus, fromStatus));
    }

    List<TaskCategory> selectPreferredCategories(
            @Param("userId") UUID userId,
            @Param("limit") int limit);

    List<RewardType> selectPreferredRewardTypes(
            @Param("userId") UUID userId,
            @Param("limit") int limit);
}
