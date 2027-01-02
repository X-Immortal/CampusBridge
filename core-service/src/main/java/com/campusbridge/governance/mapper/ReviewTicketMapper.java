package com.campusbridge.governance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.governance.dto.view.AuthorReviewView;
import com.campusbridge.governance.entity.ReviewTicket;
import com.campusbridge.governance.enums.TicketStatus;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ReviewTicketMapper extends BaseMapper<ReviewTicket> {
    default ReviewTicket lock(UUID id) {
        return selectOne(Wrappers.<ReviewTicket>lambdaQuery().eq(ReviewTicket::getId, id).last("FOR UPDATE"));
    }

    @Select("""
            SELECT status, decision_note, handled_at
              FROM content_review_tickets
             WHERE target_type=#{type} AND target_id=#{targetId} AND author_id=#{authorId}
             ORDER BY created_at DESC, id DESC LIMIT 1
            """)
    AuthorReviewView latestForAuthor(UUID authorId, ContentTarget type, UUID targetId);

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
    int decide(UUID id, TicketStatus result, UUID adminId, String note);

    @Update("""
            UPDATE content_review_tickets SET status='CANCELLED', handled_at=CURRENT_TIMESTAMP
             WHERE target_type=#{type} AND target_id=#{targetId} AND author_id=#{authorId} AND status='PENDING'
            """)
    int withdraw(ContentTarget type, UUID targetId, UUID authorId);
}
