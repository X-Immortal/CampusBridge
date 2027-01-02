package com.campusbridge.discovery.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.discovery.dto.view.FrozenTaskView;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PersonalLedgerMapper {
    @Select("""
            SELECT t.id AS task_id, t.title, o.amount, o.created_at
            FROM payment_orders o JOIN tasks t ON t.id=o.biz_id AND t.requester_id=o.payer_id
            WHERE o.biz_type='TASK_ESCROW' AND o.payer_id=#{viewer} AND o.status='FROZEN'
            ORDER BY o.created_at DESC, o.id DESC
            """)
    Page<FrozenTaskView> frozenTasks(Page<FrozenTaskView> page, UUID viewer);
}
