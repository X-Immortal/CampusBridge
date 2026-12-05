package com.campusbridge.core.governance.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.event.ContentReviewRequested;
import com.campusbridge.core.common.event.ContentReviewWithdrawn;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.ContentReviewHandler;
import com.campusbridge.core.common.spi.ContentTarget;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.file.dto.FileContent;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.governance.entity.ReviewTicket;
import com.campusbridge.core.governance.enums.TicketStatus;
import com.campusbridge.core.governance.mapper.ReviewTicketMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewTicketService {
    private final ReviewTicketMapper tickets;
    private final Map<ContentTarget, ContentReviewHandler> handlers;
    private final FileService files;
    private final ApplicationEventPublisher events;

    public ReviewTicketService(ReviewTicketMapper tickets, List<ContentReviewHandler> handlers,
                               FileService files, ApplicationEventPublisher events) {
        this.tickets = tickets;
        this.handlers = handlers.stream().collect(Collectors.toUnmodifiableMap(ContentReviewHandler::targetType,
                Function.identity()));
        this.files = files;
        this.events = events;
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void requested(ContentReviewRequested event) {
        files.lockEvidenceFiles(event.fileIds());
        var ticket = new ReviewTicket();
        ticket.setTargetType(event.targetType());
        ticket.setTargetId(event.targetId());
        ticket.setAuthorId(event.authorId());
        ticket.setTextSnapshot(event.textSnapshot());
        ticket.setFileIds(event.fileIds());
        ticket.setHitReason(event.hitReason());
        ticket.setCreatedAt(LocalDateTime.now());
        ticket.setStatus(TicketStatus.PENDING);
        if (tickets.insert(ticket) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT);
        }
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void withdrawn(ContentReviewWithdrawn event) {
        if (tickets.withdraw(event.targetType(), event.targetId(), event.authorId()) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "待审工单已关闭");
        }
    }

    @Transactional
    public ReviewTicket decide(long id, long admin, boolean approve, String reason) {
        var ticket = get(id);
        if (ticket.getStatus() != TicketStatus.PENDING) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "工单已处理");
        }
        var handler = handlers.get(ticket.getTargetType());
        if (handler == null) {
            throw new BusinessException(ErrorCode.COMMON_999_INTERNAL_ERROR, "缺少审核目标处理器");
        }
        // 撤回方持有业务行锁后关闭工单。审批采用相同顺序，再以原工单状态决定整笔事务能否提交。
        if (approve) {
            handler.approve(ticket.getTargetId(), admin);
        } else {
            if (reason == null || reason.isBlank() || reason.length() > 300) {
                throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR, "驳回原因须为 1 至 300 字");
            }
            handler.reject(ticket.getTargetId(), admin, reason);
        }
        TicketStatus result = approve ? TicketStatus.APPROVED : TicketStatus.REJECTED;
        if (tickets.decide(id, result, admin, reason) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "工单已处理");
        }
        if (ticket.getAuthorId() != admin) {
            events.publishEvent(new NotificationRequested(ticket.getAuthorId(), "CONTENT_REVIEWED", "内容审核结果",
                    approve ? "内容已通过审核" : reason, RelatedType.CONTENT_REVIEW, id));
        }
        return get(id);
    }

    public ReviewTicket get(long id) {
        var ticket = tickets.selectById(id);
        if (ticket == null) {
            throw new BusinessException(ErrorCode.REPORT_001_NOT_FOUND, "审核工单不存在");
        }
        return ticket;
    }

    public PagedResult<ReviewTicket> list(TicketStatus status, ContentTarget type, int page, int size) {
        int current = Math.max(1, page);
        int limit = Math.max(1, Math.min(size, 100));
        var rows = tickets.selectPage(new Page<>(current, limit), Wrappers.<ReviewTicket>lambdaQuery()
                .eq(status != null, ReviewTicket::getStatus, status).eq(type != null, ReviewTicket::getTargetType, type)
                .orderByDesc(ReviewTicket::getCreatedAt, ReviewTicket::getId));
        return new PagedResult<>(rows.getRecords(), current, limit, rows.getTotal());
    }

    public FileContent image(long ticketId, long fileId) {
        var ticket = get(ticketId);
        if (ticket.getFileIds() == null || !ticket.getFileIds().contains(fileId)) {
            throw new BusinessException(ErrorCode.FILE_003_NOT_FOUND);
        }
        return files.read(fileId);
    }
}
