package com.campusbridge.core.credit.mapper;

import com.campusbridge.core.credit.dto.view.CreditProfile;
import com.campusbridge.core.credit.enums.CreditEvent;
import com.campusbridge.core.credit.enums.CreditLevel;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CreditLedgerMapper {
    @Insert("INSERT INTO user_credits(user_id, score, level) VALUES(#{userId},70,'GOOD')")
    int open(long userId);

    @Select("SELECT score,level FROM user_credits WHERE user_id=#{userId}")
    CreditProfile profile(long userId);

    @Select("SELECT score FROM user_credits WHERE user_id=#{userId} FOR UPDATE")
    Integer lock(long userId);

    @Select("""
            <script>
            SELECT id FROM credit_records
            WHERE ((user_id=#{left} AND counterparty_id=#{right}) OR (user_id=#{right} AND counterparty_id=#{left}))
              AND event_type IN
              <foreach collection="events" item="event" open="(" separator="," close=")">#{event}</foreach>
              AND created_at &gt;= #{start} AND created_at &lt; #{end}
            LIMIT 1 FOR UPDATE
            </script>
            """)
    Long dailyCompletion(long left, long right, List<CreditEvent> events, LocalDateTime start, LocalDateTime end);

    @Select("""
            <script>
            SELECT id FROM credit_records
            WHERE user_id=#{userId} AND counterparty_id=#{counterpartyId}
              AND event_type IN
              <foreach collection="events" item="event" open="(" separator="," close=")">#{event}</foreach>
              AND created_at &gt;= #{start} AND created_at &lt; #{end}
            LIMIT 1 FOR UPDATE
            </script>
            """)
    Long dailyRecord(long userId, long counterpartyId, List<CreditEvent> events,
                     LocalDateTime start, LocalDateTime end);

    @Select("""
            SELECT id FROM credit_records
            WHERE user_id=#{userId} AND event_type='FIRST_VERIFIED' LIMIT 1 FOR UPDATE
            """)
    Long firstVerified(long userId);

    @Update("UPDATE user_credits SET score=#{score},level=#{level} WHERE user_id=#{userId}")
    int update(long userId, int score, CreditLevel level);

    @Insert("""
            INSERT INTO credit_records(user_id,counterparty_id,event_type,change_value,score_after,
                                       reason,source_type,source_id,created_at)
            VALUES(#{userId},#{counterparty},#{event},#{change},#{score},#{event.reason},#{event.source},
                   #{sourceId},#{now})
            """)
    int append(long userId, Long counterparty, CreditEvent event, int change, int score,
               long sourceId, LocalDateTime now);
}
