package com.campusbridge.dashboard;

import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.dashboard.dto.view.DashboardSummary;
import com.campusbridge.dashboard.dto.view.DashboardTodo;
import com.campusbridge.dashboard.dto.view.DashboardTrend;
import com.campusbridge.dashboard.dto.view.ReportStatusCount;
import com.campusbridge.dashboard.dto.view.ReportTargetCount;
import com.campusbridge.dashboard.dto.view.TaskStatusCount;
import com.campusbridge.dashboard.enums.DashboardTodoType;
import com.campusbridge.dashboard.mapper.AdminDashboardMapper;
import com.campusbridge.dashboard.service.impl.AdminDashboardServiceImpl;
import com.campusbridge.governance.enums.ReportState;
import com.campusbridge.support.ContentMySqlSupport;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_MYSQL_TEST_URL", matches = ".+")
@Transactional
class AdminDashboardMySqlTest extends ContentMySqlSupport {
    @Test
    void emptyDashboardReturnsZeroCountsWithoutInventingDistributionRows() {
        jdbc.update("DELETE FROM users WHERE id IN (1,2)");
        var dashboard = new AdminDashboardServiceImpl(session.getMapper(AdminDashboardMapper.class));
        var summary = dashboard.getSummary();
        assertThat(summary).isEqualTo(new DashboardSummary(
                0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, summary.updatedAt()));
        assertThat(dashboard.getTodos()).extracting(DashboardTodo::count).containsExactly(0L, 0L, 0L, 0L);
        assertThat(dashboard.getTaskStatusStats()).isEmpty();
        assertThat(dashboard.getReportStatusStats()).isEmpty();
        assertThat(dashboard.getReportTargetTypeStats()).isEmpty();
    }

    @Test
    void dashboardAggregatesSummaryTrendsDistributionsAndTodos() {
        LocalDate today = LocalDate.now();
        LocalDateTime firstDay = today.minusDays(2).atTime(12, 0);
        LocalDateTime lastDay = today.atTime(12, 0);
        insertPost();
        seedDashboardRows(firstDay, lastDay);
        var dashboard = new AdminDashboardServiceImpl(session.getMapper(AdminDashboardMapper.class));

        var summary = dashboard.getSummary();
        assertThat(summary.updatedAt()).isNotNull();
        assertThat(summary).isEqualTo(new DashboardSummary(
                2L, 1L, 4L, 2L, 1L, 2L, 1L, 2L, 3L, 1L, summary.updatedAt()));
        var day = DateTimeFormatter.ofPattern("MM-dd");
        assertThat(dashboard.getTrends(3)).isEqualTo(new DashboardTrend(
                List.of(today.minusDays(2).format(day), today.minusDays(1).format(day), today.format(day)),
                List.of(1L, 0L, 1L), List.of(2L, 0L, 1L), List.of(1L, 0L, 1L)));
        assertThat(dashboard.getTaskStatusStats()).containsExactlyInAnyOrder(
                new TaskStatusCount(TaskStatus.OPEN, 1L), new TaskStatusCount(TaskStatus.DISPUTED, 1L),
                new TaskStatusCount(TaskStatus.COMPLETED, 1L), new TaskStatusCount(TaskStatus.CANCELLED, 1L));
        assertThat(dashboard.getReportStatusStats()).containsExactlyInAnyOrder(
                new ReportStatusCount(ReportState.PENDING, 2L), new ReportStatusCount(ReportState.DISMISSED, 1L));
        assertThat(dashboard.getReportTargetTypeStats()).containsExactlyInAnyOrder(
                new ReportTargetCount(ReportTarget.POST, 1L), new ReportTargetCount(ReportTarget.TASK, 2L));
        assertThat(dashboard.getTodos()).extracting(DashboardTodo::type, DashboardTodo::count)
                .containsExactlyInAnyOrder(
                        tuple(DashboardTodoType.VERIFICATION, 1L), tuple(DashboardTodoType.REPORT, 2L),
                        tuple(DashboardTodoType.CONTENT_REVIEW, 3L), tuple(DashboardTodoType.DISPUTED_TASK, 1L));
    }

    private void seedDashboardRows(LocalDateTime firstDay, LocalDateTime lastDay) {
        jdbc.update("UPDATE users SET created_at=? WHERE id=1", firstDay);
        jdbc.update("UPDATE users SET created_at=? WHERE id=2", lastDay);
        jdbc.update("UPDATE posts SET created_at=? WHERE id=10", firstDay);
        jdbc.update("""
                INSERT INTO posts(id,author_id,title,content,status,comments_closed,created_at)
                VALUES (11,1,'Closed','Body','PUBLISHED',TRUE,?), (12,1,'Deleted','Body','DELETED',FALSE,?)
                """, lastDay, lastDay);
        jdbc.update("""
                INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,deadline,
                    delivery_deadline,reward_type,completion_standard,status,created_at,
                    provider_id,accepted_at,cancelled_at,cancellation_reason)
                VALUES (20,1,'ERRAND','DIRECT_ACCEPT','Open','Body','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver','OPEN',?,NULL,NULL,NULL,NULL),
                    (21,1,'ERRAND','DIRECT_ACCEPT','Active','Body','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver',
                        'DISPUTED',?,2,NOW(),NULL,NULL),
                    (22,1,'ERRAND','DIRECT_ACCEPT','Done','Body','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver','COMPLETED',?,2,NOW(),NULL,NULL),
                    (23,1,'ERRAND','DIRECT_ACCEPT','Closed','Body','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver',
                        'CANCELLED',?,NULL,NULL,NOW(),'REQUESTER_CANCELLED')
                """, firstDay, firstDay, lastDay, firstDay.minusDays(1));
        jdbc.update("""
                INSERT INTO task_disputes(task_id,initiator_id,initiator_role,reason,status)
                VALUES (21,1,'REQUESTER','Test','OPEN'), (22,1,'REQUESTER','Test','RESOLVED')
                """);
        jdbc.update("""
                INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size)
                VALUES (40,1,'VERIFICATION','dashboard-proof.png','proof.png','image/png',1)
                """);
        jdbc.update("""
                INSERT INTO campus_verifications(user_id,real_name_cipher,student_number_cipher,student_number_hash,
                    school,evidence_file_id,status)
                VALUES (1,'fixture','fixture',SHA2('dashboard-1',256),'School',40,'VERIFIED'),
                    (1,'fixture','fixture',SHA2('dashboard-2',256),'School',40,'REJECTED'),
                    (2,'fixture','fixture',SHA2('dashboard-3',256),'School',40,'PENDING')
                """);
        jdbc.update("""
                INSERT INTO reports(reporter_id,target_type,target_id,reason,description,evidence_snapshot,status)
                VALUES (2,'POST',10,'Test','Check the post',JSON_OBJECT(),'PENDING'),
                    (2,'TASK',20,'Test','Check the task',JSON_OBJECT(),'PENDING'),
                    (2,'TASK',23,'Test','Check the task',JSON_OBJECT(),'DISMISSED')
                """);
        jdbc.update("""
                INSERT INTO content_review_tickets(target_type,target_id,author_id,text_snapshot,hit_reason,status)
                VALUES ('POST',10,1,JSON_OBJECT(),'Test','APPROVED'), ('POST',10,1,JSON_OBJECT(),'Test','PENDING'),
                    ('POST',11,1,JSON_OBJECT(),'Test','PENDING'), ('TASK',20,1,JSON_OBJECT(),'Test','PENDING')
                """);
    }
}
