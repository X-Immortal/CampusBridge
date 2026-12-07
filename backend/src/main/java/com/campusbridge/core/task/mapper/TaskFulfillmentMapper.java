package com.campusbridge.core.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.task.dto.view.FulfillmentParticipants;
import com.campusbridge.core.task.dto.view.FulfillmentView;
import com.campusbridge.core.task.entity.TaskFulfillment;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import com.campusbridge.core.task.enums.FulfillmentRole;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TaskFulfillmentMapper extends BaseMapper<TaskFulfillment> {
    List<FulfillmentView> listReadable(long taskId, long viewer, boolean admin);

    TaskFulfillment selectReadable(long fulfillmentId, long viewer, boolean admin);

    default Page<TaskFulfillment> selectMine(Page<TaskFulfillment> page, long viewer, FulfillmentRole role) {
        return selectPage(page, Wrappers.<TaskFulfillment>lambdaQuery()
                .and(query -> query.eq(role != FulfillmentRole.PROVIDER, TaskFulfillment::getRequesterId, viewer)
                        .or(role == null)
                        .eq(role != FulfillmentRole.REQUESTER, TaskFulfillment::getProviderId, viewer))
                .orderByDesc(TaskFulfillment::getAcceptedAt, TaskFulfillment::getId));
    }

    FulfillmentParticipants participants(long taskId, Long fulfillmentId);

    @Select("SELECT * FROM task_fulfillments WHERE task_id=#{taskId} AND id=#{id} FOR UPDATE")
    TaskFulfillment lock(long taskId, long id);

    default int updateFromStatus(TaskFulfillment fulfillment, FulfillmentStatus expected) {
        return update(fulfillment, Wrappers.<TaskFulfillment>lambdaUpdate()
                .eq(TaskFulfillment::getId, fulfillment.getId()).eq(TaskFulfillment::getStatus, expected));
    }
}
