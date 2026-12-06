package com.campusbridge.core.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbridge.core.payment.entity.PaymentOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PaymentOrderMapper extends BaseMapper<PaymentOrder> {
    @Select("""
            SELECT * FROM payment_orders
            WHERE biz_type='TASK_ESCROW' AND biz_id=#{taskId} AND status='FROZEN'
            FOR UPDATE
            """)
    PaymentOrder lockFrozenOrder(long taskId);

    @Update("""
            UPDATE payment_orders SET status='SETTLED',payee_id=#{payeeId},settled_at=CURRENT_TIMESTAMP
            WHERE id=#{orderId} AND status='FROZEN'
            """)
    int settle(long orderId, long payeeId);

    @Update("""
            UPDATE payment_orders SET status='REFUNDED',refunded_at=CURRENT_TIMESTAMP
            WHERE id=#{orderId} AND status='FROZEN'
            """)
    int refund(long orderId);
}
