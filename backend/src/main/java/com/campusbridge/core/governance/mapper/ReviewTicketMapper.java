package com.campusbridge.core.governance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.common.spi.ContentTarget;
import com.campusbridge.core.governance.entity.ReviewTicket;
import com.campusbridge.core.governance.enums.TicketStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ReviewTicketMapper extends BaseMapper<ReviewTicket> {
    default Page<ReviewTicket> pageTickets(Page<ReviewTicket> page, TicketStatus status, ContentTarget type) {
        return selectPage(page, Wrappers.<ReviewTicket>lambdaQuery()
                .eq(status != null, ReviewTicket::getStatus, status)
                .eq(type != null, ReviewTicket::getTargetType, type)
                .orderByDesc(ReviewTicket::getCreatedAt, ReviewTicket::getId));
    }

    @Update("""
            UPDATE content_review_tickets SET status=#{result}, handler_id=#{adminId},
                   decision_note=#{note}, handled_at=CURRENT_TIMESTAMP
             WHERE id=#{id} AND status='PENDING'
            """)
    int decide(long id, TicketStatus result, long adminId, String note);

    @Update("""
            UPDATE content_review_tickets SET status='CANCELLED', handled_at=CURRENT_TIMESTAMP
             WHERE target_type=#{type} AND target_id=#{targetId} AND author_id=#{authorId} AND status='PENDING'
            """)
    int withdraw(ContentTarget type, long targetId, long authorId);
}
