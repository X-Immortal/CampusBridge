package com.campusbridge.payment.mapper;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PointCheckInMapper {
    @Insert("INSERT INTO point_check_ins(user_id,check_in_date,reward_amount) VALUES(#{userId},#{date},#{amount})")
    int insertCheckIn(UUID userId, LocalDate date, int amount);

    @Select("""
            SELECT check_in_date FROM point_check_ins
            WHERE user_id = #{userId} AND check_in_date BETWEEN #{start} AND #{until}
            ORDER BY check_in_date DESC
            """)
    List<LocalDate> selectDates(UUID userId, LocalDate start, LocalDate until);
}
