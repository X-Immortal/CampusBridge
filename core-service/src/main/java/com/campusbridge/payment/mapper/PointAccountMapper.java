package com.campusbridge.payment.mapper;

import com.campusbridge.payment.entity.PointAccount;
import java.time.LocalDate;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PointAccountMapper {
    String ACCOUNT = "SELECT user_id,balance,frozen_balance FROM point_accounts WHERE user_id=#{userId}";

    @Insert("INSERT INTO point_accounts(user_id) VALUES(#{userId})")
    int open(long userId);

    record AccountRow(long userId, int balance, int frozenBalance, boolean checkedInToday) {
    }

    @Select("""
            SELECT a.user_id, a.balance, a.frozen_balance,
                   EXISTS (SELECT 1 FROM point_check_ins c
                           WHERE c.user_id=a.user_id AND c.check_in_date=#{date}) AS checked_in_today
            FROM point_accounts a WHERE a.user_id=#{userId}
            """)
    AccountRow view(long userId, LocalDate date);

    @Select(ACCOUNT + " FOR UPDATE")
    PointAccount lockAccount(long userId);

    @Update("UPDATE point_accounts SET balance=#{balance},frozen_balance=#{frozenBalance} WHERE user_id=#{userId}")
    int updateAccount(PointAccount account);
}
