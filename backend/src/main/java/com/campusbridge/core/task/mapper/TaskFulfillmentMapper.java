package com.campusbridge.core.task.mapper;

import com.campusbridge.core.task.dto.view.FulfillmentParticipants;
import com.campusbridge.core.task.dto.view.FulfillmentView;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbridge.core.task.entity.TaskFulfillment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface TaskFulfillmentMapper extends BaseMapper<TaskFulfillment> {
    String READABLE_BY_VIEWER = """
            (f.requester_id = #{viewer} OR f.provider_id = #{viewer}
                OR (#{admin} AND EXISTS (SELECT 1 FROM task_disputes d
                    WHERE d.fulfillment_id = f.id AND d.handler_id = #{viewer})))
            """;

    @Select("""
            SELECT f.id, f.provider_id, f.status, f.accepted_at FROM task_fulfillments f
            WHERE f.task_id = #{taskId} AND
            """ + READABLE_BY_VIEWER + " ORDER BY f.id DESC")
    List<FulfillmentView> listReadable(long taskId, long viewer, boolean admin);

    @Select("""
            SELECT f.id, f.requester_id, f.provider_id, f.status
            FROM tasks t JOIN task_fulfillments f ON f.task_id = t.id
                AND f.id = COALESCE(#{fulfillmentId}, t.current_fulfillment_id)
            WHERE t.id = #{taskId}
            """)
    FulfillmentParticipants participants(long taskId, Long fulfillmentId);
}
