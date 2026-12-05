package com.campusbridge.core.payment.mapper;

import java.time.LocalDate;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PointCheckInMapper {
    @Insert("INSERT INTO point_check_ins(user_id,check_in_date,reward_amount) VALUES(#{userId},#{date},#{amount})")
    int insertCheckIn(long userId, LocalDate date, int amount);
}
