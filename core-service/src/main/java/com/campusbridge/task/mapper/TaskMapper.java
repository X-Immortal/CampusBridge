package com.campusbridge.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.task.dto.query.MyTaskQuery;
import com.campusbridge.task.dto.query.TaskQuery;
import com.campusbridge.task.dto.view.BreachCounts;
import com.campusbridge.task.dto.view.CompletionCounts;
import com.campusbridge.task.dto.view.PublicTaskSummary;
import com.campusbridge.task.dto.view.TaskOverviewItem;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.apache.ibatis.annotations.MapKey;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface TaskMapper extends BaseMapper<Task> {

    @MapKey("userId")
    Map<UUID, CompletionCounts> completions(Set<UUID> userIds);

    BreachCounts breaches(UUID userId);

    TaskView selectVisibleDetail(@Param("id") UUID id, @Param("viewer") UUID viewer, @Param("admin") boolean admin);

    default Task selectByIdForUpdate(UUID id) {
        return selectOne(Wrappers.<Task>lambdaQuery().eq(Task::getId, id).last("FOR UPDATE"));
    }

    Page<TaskView> selectRecruiting(Page<TaskView> page, @Param("query") TaskQuery query,
                                    @Param("now") LocalDateTime now);

    Page<TaskView> selectWorkspace(Page<TaskView> page, @Param("viewer") UUID viewer,
                                   @Param("query") MyTaskQuery query);

    long countPending(UUID viewer, LocalDateTime now);

    List<TaskOverviewItem> selectPending(UUID viewer, LocalDateTime now,
                                          long offset, int limit);

    List<TaskView> selectRecommendedTasks(@Param("size") int size, @Param("now") LocalDateTime now);

    default int updateFromStatus(Task task, TaskStatus expected) {
        return update(task, Wrappers.<Task>lambdaUpdate().eq(Task::getId, task.getId()).eq(Task::getStatus, expected));
    }

    default IPage<PublicTaskSummary> selectPublicSummaries(Page<Task> page, UUID userId) {
        var rows = selectPage(page, Wrappers.<Task>lambdaQuery()
                .select(Task::getId, Task::getTitle, Task::getDescription, Task::getCategory, Task::getMatchingMode,
                        Task::getStatus, Task::getRewardType, Task::getRewardAmount, Task::getRewardDescription,
                        Task::getCampus, Task::getLocation, Task::getDeliveryLocation,
                        Task::getDeadline, Task::getDeliveryDeadline, Task::getCreatedAt)
                .eq(Task::getRequesterId, userId)
                .in(Task::getStatus, TaskStatus.OPEN, TaskStatus.IN_PROGRESS,
                        TaskStatus.PENDING_CONFIRMATION, TaskStatus.DISPUTED, TaskStatus.COMPLETED)
                .orderByDesc(Task::getCreatedAt, Task::getId));
        return rows.convert(PublicTaskSummary::from);
    }

    List<Campus> selectPreferredCampuses(
            @Param("userId") UUID userId,
            @Param("limit") int limit);

}
