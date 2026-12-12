package com.campusbridge.discovery.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.discovery.dto.view.CreditHistoryView;
import com.campusbridge.discovery.dto.view.FrozenTaskView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PersonalLedgerMapper {
    @Select("""
            SELECT t.id AS task_id, t.title, o.amount, o.created_at
            FROM payment_orders o JOIN tasks t ON t.id=o.biz_id AND t.requester_id=o.payer_id
            WHERE o.biz_type='TASK_ESCROW' AND o.payer_id=#{viewer} AND o.status='FROZEN'
            ORDER BY o.id DESC
            """)
    Page<FrozenTaskView> frozenTasks(Page<FrozenTaskView> page, long viewer);

    @Select("""
            SELECT c.id, c.reason, c.change_value, c.score_after, c.source_type, c.source_id,
                   CASE WHEN c.source_type='FULFILLMENT' THEN c.source_id ELSE r.fulfillment_id END AS fulfillment_id,
                   c.created_at
            FROM credit_records c
            LEFT JOIN reviews r ON c.source_type='REVIEW' AND r.id=c.source_id AND r.reviewee_id=c.user_id
            WHERE c.user_id=#{viewer} ORDER BY c.id DESC
            """)
    Page<CreditHistoryView> creditHistory(Page<CreditHistoryView> page, long viewer);
}
