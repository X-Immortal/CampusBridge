package com.campusbridge.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbridge.payment.entity.PaymentOrder;
import com.campusbridge.payment.enums.EscrowStatus;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PaymentOrderMapper extends BaseMapper<PaymentOrder> {
    @Select("SELECT status FROM payment_orders WHERE biz_type='TASK_ESCROW' AND biz_id=#{taskId}")
    EscrowStatus escrowStatus(UUID taskId);

    @Select("""
            SELECT * FROM payment_orders
            WHERE biz_type='TASK_ESCROW' AND biz_id=#{taskId}
            FOR UPDATE
            """)
    PaymentOrder lockTaskOrder(UUID taskId);

    @Update("""
            UPDATE payment_orders SET status='SETTLED',payee_id=#{payeeId},settled_at=CURRENT_TIMESTAMP
            WHERE id=#{orderId} AND status='FROZEN'
            """)
    int settle(UUID orderId, UUID payeeId);

    @Update("""
            UPDATE payment_orders SET status='REFUNDED',refunded_at=CURRENT_TIMESTAMP
            WHERE id=#{orderId} AND status='FROZEN'
            """)
    int refund(UUID orderId);
}
