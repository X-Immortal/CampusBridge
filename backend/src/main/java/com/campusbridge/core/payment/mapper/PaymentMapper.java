package com.campusbridge.core.payment.mapper;

import com.campusbridge.core.payment.entity.PaymentOrder;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.payment.entity.PointAccount;
import com.campusbridge.core.payment.entity.PointTransaction;
import java.time.LocalDate;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PaymentMapper {
    String ACCOUNT = "SELECT user_id,balance,frozen_balance FROM point_accounts WHERE user_id=#{userId}";

    @Insert("INSERT INTO point_accounts(user_id) VALUES(#{userId})")
    int open(long userId);

    @Select(ACCOUNT)
    PointAccount account(long userId);

    @Select(ACCOUNT + " FOR UPDATE")
    PointAccount lockAccount(long userId);

    @Select("SELECT COUNT(*) FROM point_transactions WHERE user_id=#{userId} AND type='INITIAL_VERIFICATION'")
    int verificationAwards(long userId);

    @Insert("INSERT INTO point_check_ins(user_id,check_in_date,reward_amount) VALUES(#{userId},#{date},5)")
    int insertCheckIn(long userId, LocalDate date);

    @Update("UPDATE point_accounts SET balance=#{balance},frozen_balance=#{frozenBalance} WHERE user_id=#{userId}")
    int updateAccount(PointAccount account);

    @Insert("""
            INSERT INTO point_transactions(user_id,payment_order_id,type,balance_delta,frozen_delta,
                balance_after,frozen_after,biz_type,biz_id,remark)
            VALUES(#{after.userId},#{orderId},#{type},#{delta},#{frozenDelta},#{after.balance},#{after.frozenBalance},
                #{bizType},#{bizId},#{remark})
            """)
    int record(PointAccount after, Long orderId, PointTransaction.Type type, int delta, int frozenDelta,
               String bizType, Long bizId, String remark);

    @Select("""
            SELECT id,payment_order_id,type,balance_delta,frozen_delta,balance_after,frozen_after,biz_type,biz_id,
                remark,created_at FROM point_transactions
            WHERE user_id=#{userId} AND (#{before} IS NULL OR id < #{before})
            ORDER BY id DESC
            """)
    Page<PointTransaction> transactions(Page<PointTransaction> page, long userId, Long before);

    @Insert("""
            INSERT INTO payment_orders(order_no,biz_type,biz_id,payer_id,amount,channel)
            VALUES(#{number},'TASK_ESCROW',#{taskId},#{payerId},#{amount},'POINT')
            """)
    int insertOrder(String number, long taskId, long payerId, int amount);

    @Select("""
            SELECT id,biz_id AS task_id,payer_id,payee_id,amount,status,channel FROM payment_orders
            WHERE biz_type='TASK_ESCROW' AND biz_id=#{taskId} FOR UPDATE
            """)
    PaymentOrder lockOrder(long taskId);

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
