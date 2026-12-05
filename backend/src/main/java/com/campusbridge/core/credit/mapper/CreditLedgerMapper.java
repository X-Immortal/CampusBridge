package com.campusbridge.core.credit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbridge.core.credit.entity.CreditRecord;
import com.campusbridge.core.credit.enums.CreditEvent;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface CreditLedgerMapper extends BaseMapper<CreditRecord> {
    Long dailyCompletion(long left, long right, List<CreditEvent> events, LocalDateTime start, LocalDateTime end);

    Long dailyRecord(long userId, long counterpartyId, List<CreditEvent> events,
                     LocalDateTime start, LocalDateTime end);

    @Select("""
            SELECT id FROM credit_records
            WHERE user_id=#{userId} AND event_type='FIRST_VERIFIED' LIMIT 1 FOR UPDATE
            """)
    Long firstVerified(long userId);
}
