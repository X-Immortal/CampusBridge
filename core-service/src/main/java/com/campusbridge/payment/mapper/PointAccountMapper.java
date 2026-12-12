package com.campusbridge.payment.mapper;

import com.campusbridge.payment.entity.PointAccount;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PointAccountMapper {
    String ACCOUNT = "SELECT user_id,balance,frozen_balance FROM point_accounts WHERE user_id=#{userId}";

    @Insert("INSERT INTO point_accounts(user_id) VALUES(#{userId})")
    int open(long userId);

    @Select(ACCOUNT)
    PointAccount find(long userId);

    @Select(ACCOUNT + " FOR UPDATE")
    PointAccount lockAccount(long userId);

    @Update("UPDATE point_accounts SET balance=#{balance},frozen_balance=#{frozenBalance} WHERE user_id=#{userId}")
    int updateAccount(PointAccount account);
}
