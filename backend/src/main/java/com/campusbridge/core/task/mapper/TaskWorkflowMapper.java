package com.campusbridge.core.task.mapper;

import com.campusbridge.core.task.dto.view.TaskApplicationCandidateView;
import com.campusbridge.core.task.entity.TaskFulfillment;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TaskWorkflowMapper {
    @Select("""
            SELECT t.id FROM tasks t LEFT JOIN task_fulfillments f ON f.id=t.current_fulfillment_id
            WHERE t.id>#{after} AND ((t.status='OPEN' AND t.deadline<=#{now}) OR
                (t.status='IN_PROGRESS' AND f.status='PENDING_CONFIRMATION' AND f.submitted_at<=#{pendingBefore}))
            ORDER BY t.id LIMIT 100
            """)
    List<Long> due(long after, LocalDateTime now, LocalDateTime pendingBefore);

    @Select("SELECT * FROM task_fulfillments WHERE task_id=#{taskId} AND id=#{id} FOR UPDATE")
    TaskFulfillment lockFulfillment(long taskId, long id);

    @Insert("""
            INSERT INTO task_histories(task_id,fulfillment_id,from_status,to_status,operator_id,event_type,
                note,created_at)
            VALUES(#{taskId},#{fid},#{previous},#{next},#{actor},#{event},#{note},#{now})
            """)
    int record(long taskId, Long fid, String previous, String next, Long actor,
               TaskHistoryEventType event, String note, LocalDateTime now);

    @Select("""
            SELECT a.id AS application_id,a.applicant_id,p.nickname,
                CASE WHEN p.avatar_file_id IS NOT NULL
                     THEN CONCAT('/api/v1/users/',a.applicant_id,'/avatar') END AS avatar_url,
                p.bio,p.campus,p.college,NULL AS verified,c.level AS credit_level,c.score AS credit_score,
                NULL AS review_summary,a.message,a.status,a.created_at
            FROM task_applications a LEFT JOIN user_profiles p ON p.user_id=a.applicant_id
            LEFT JOIN user_credits c ON c.user_id=a.applicant_id
            WHERE a.task_id=#{taskId} ORDER BY a.created_at DESC,a.id DESC
            """)
    List<TaskApplicationCandidateView> candidates(long taskId);

    @Select("""
            SELECT MAX(created_at) FROM task_histories WHERE task_id=#{taskId} AND event_type=#{event}
              AND (fulfillment_id=#{fid} OR (#{fid} IS NULL AND fulfillment_id IS NULL))
              AND id > COALESCE((SELECT MAX(id) FROM task_histories WHERE task_id=#{taskId}
                  AND (fulfillment_id=#{fid} OR (#{fid} IS NULL AND fulfillment_id IS NULL))
                  AND event_type IN ('UPDATED','PROOF_SUBMITTED','CREATED',
                      'MODERATION_APPROVED')),0)
            """)
    LocalDateTime reminder(long taskId, Long fid, TaskHistoryEventType event);
}
