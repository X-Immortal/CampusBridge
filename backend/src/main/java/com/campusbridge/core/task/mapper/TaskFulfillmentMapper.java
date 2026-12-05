package com.campusbridge.core.task.mapper;

import com.campusbridge.core.task.dto.view.FulfillmentView;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbridge.core.task.entity.TaskFulfillment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface TaskFulfillmentMapper extends BaseMapper<TaskFulfillment> {
    String READABLE_BY_VIEWER = """
            (f.requester_id = #{viewer} OR f.provider_id = #{viewer} OR EXISTS (
                SELECT 1 FROM task_disputes d JOIN users u ON u.id = d.handler_id
                WHERE d.fulfillment_id = f.id AND d.handler_id = #{viewer} AND u.enabled = 1 AND u.role = 'ADMIN'))
            """;

    @Select("""
            SELECT f.id, f.provider_id, f.status, f.accepted_at FROM task_fulfillments f
            WHERE f.task_id = #{taskId} AND
            """ + READABLE_BY_VIEWER + " ORDER BY f.id DESC")
    List<FulfillmentView> listReadable(Long taskId, Long viewer);
}
