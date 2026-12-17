package com.campusbridge.dashboard.mapper;

import com.campusbridge.dashboard.dto.view.DailyCount;
import com.campusbridge.dashboard.dto.view.ReportStatusCount;
import com.campusbridge.dashboard.dto.view.ReportTargetCount;
import com.campusbridge.dashboard.dto.view.TaskStatusCount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface AdminDashboardMapper {

    long countAllUsers();

    long countVerifiedUsers();

    long countAllTasks();

    long countActiveTasks();

    long countCompletedTasks();

    long countAllPosts();

    long countPendingVerifications();

    long countPendingContentReviews();

    long countPendingReports();

    long countDisputedTasks();

    List<DailyCount> countNewUsersByDay(@Param("from") LocalDateTime from);

    List<DailyCount> countNewTasksByDay(@Param("from") LocalDateTime from);

    List<DailyCount> countNewPostsByDay(@Param("from") LocalDateTime from);

    List<TaskStatusCount> countTasksByStatus();

    List<ReportStatusCount> countReportsByStatus();

    List<ReportTargetCount> countReportsByTargetType();
}
