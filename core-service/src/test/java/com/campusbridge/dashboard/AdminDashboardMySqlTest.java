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
import org.springframework.transaction.annotation.Transactional;

import static com.campusbridge.support.TestIds.newId;
import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@Transactional
class AdminDashboardMySqlTest extends ContentMySqlSupport {
    @Test
    void emptyDashboardReturnsZeroCountsWithoutInventingDistributionRows() {
        jdbc.update("DELETE FROM users WHERE id IN (?,?)", uid(1), uid(2));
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
        jdbc.update("UPDATE users SET created_at=? WHERE id=?", firstDay, uid(1));
        jdbc.update("UPDATE users SET created_at=? WHERE id=?", lastDay, uid(2));
        jdbc.update("UPDATE posts SET created_at=? WHERE id=?", firstDay, uid(10));
        jdbc.update("""
                INSERT INTO posts(id,author_id,title,content,status,comments_closed,created_at)
                VALUES (?,?,'Closed','Body','PUBLISHED',TRUE,?), (?,?,'Deleted','Body','DELETED',FALSE,?)
                """, uid(11), uid(1), lastDay, uid(12), uid(1), lastDay);
        jdbc.update("""
                INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,deadline,
                    delivery_deadline,reward_type,completion_standard,status,created_at,
                    provider_id,accepted_at,cancelled_at,cancellation_reason)
                VALUES (?,?,'ERRAND','DIRECT_ACCEPT','Open','Body','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver','OPEN',?,NULL,NULL,NULL,NULL),
                    (?,?,'ERRAND','DIRECT_ACCEPT','Active','Body','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver',
                        'DISPUTED',?,?,NOW(),NULL,NULL),
                    (?,?,'ERRAND','DIRECT_ACCEPT','Done','Body','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver','COMPLETED',?,?,NOW(),NULL,NULL),
                    (?,?,'ERRAND','DIRECT_ACCEPT','Closed','Body','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver',
                        'CANCELLED',?,NULL,NULL,NOW(),'REQUESTER_CANCELLED')
                """,
                uid(20), uid(1), firstDay, uid(21), uid(1), firstDay, uid(2), uid(22), uid(1), lastDay, uid(2),
                        uid(23), uid(1), firstDay.minusDays(1));
        jdbc.update("""
                INSERT INTO task_disputes(id,task_id,initiator_id,initiator_role,reason,status)
                VALUES (?,?,?,'REQUESTER','Test','OPEN'), (?,?,?,'REQUESTER','Test','RESOLVED')
                """, newId(), uid(21), uid(1), newId(), uid(22), uid(1));
        jdbc.update("""
                INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size)
                VALUES (?,?,'VERIFICATION','dashboard-proof.png','proof.png','image/png',1)
                """, uid(40), uid(1));
        jdbc.update("""
                INSERT INTO campus_verifications(id,user_id,real_name_cipher,student_number_cipher,student_number_hash,
                    school,evidence_file_id,status)
                VALUES (?,?,'fixture','fixture',SHA2('dashboard-1',256),'School',?,'VERIFIED'),
                    (?,?,'fixture','fixture',SHA2('dashboard-2',256),'School',?,'REJECTED'),
                    (?,?,'fixture','fixture',SHA2('dashboard-3',256),'School',?,'PENDING')
                """,
                newId(), uid(1), uid(40), newId(), uid(1), uid(40), newId(), uid(2), uid(40));
        jdbc.update("""
                INSERT INTO reports(id,reporter_id,target_type,target_id,reason,description,evidence_snapshot,status)
                VALUES (?,?,'POST',?,'Test','Check the post',JSON_OBJECT(),'PENDING'),
                    (?,?,'TASK',?,'Test','Check the task',JSON_OBJECT(),'PENDING'),
                    (?,?,'TASK',?,'Test','Check the task',JSON_OBJECT(),'DISMISSED')
                """,
                newId(), uid(2), uid(10), newId(), uid(2), uid(20), newId(), uid(2), uid(23));
        jdbc.update("""
                INSERT INTO content_review_tickets(id,target_type,target_id,author_id,text_snapshot,hit_reason,status)
                VALUES (?,'POST',?,?,JSON_OBJECT(),'Test','APPROVED'), (?,'POST',?,?,JSON_OBJECT(),'Test','PENDING'),
                    (?,'POST',?,?,JSON_OBJECT(),'Test','PENDING'), (?,'TASK',?,?,JSON_OBJECT(),'Test','PENDING')
                """,
                newId(), uid(10), uid(1), newId(), uid(10), uid(1), newId(), uid(11), uid(1), newId(), uid(20), uid(1));
    }
}
