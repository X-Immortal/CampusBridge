package com.campusbridge.governance.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.error.RecruitmentExpiredException;
import com.campusbridge.common.event.ContentReviewRequested;
import com.campusbridge.common.event.ContentReviewWithdrawn;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.spi.ContentReviewHandler;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.file.service.FileService;
import com.campusbridge.governance.dto.view.AuthorReviewView;
import com.campusbridge.governance.entity.ReviewTicket;
import com.campusbridge.governance.enums.TicketStatus;
import com.campusbridge.governance.mapper.ReviewTicketMapper;
import com.campusbridge.governance.service.ReviewTicketService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewTicketServiceImpl implements ReviewTicketService {
    private final ReviewTicketMapper tickets;
    private final Map<ContentTarget, ContentReviewHandler> handlers;
    private final FileService files;
    private final ApplicationEventPublisher events;

    public ReviewTicketServiceImpl(ReviewTicketMapper tickets, List<ContentReviewHandler> handlers,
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
        ticket.setStatus(TicketStatus.PENDING);
        if (tickets.insert(ticket) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void withdrawn(ContentReviewWithdrawn event) {
        if (tickets.withdraw(event.targetType(), event.targetId(), event.authorId()) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "待审工单已关闭");
        }
    }

    @Transactional(noRollbackFor = RecruitmentExpiredException.class)
    @Override
    public ReviewTicket decide(UUID id, UUID admin, boolean approve, String reason) {
        var ticket = get(id);
        if (ticket.getStatus() != TicketStatus.PENDING) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "工单已处理");
        }
        var handler = handlers.get(ticket.getTargetType());
        if (handler == null) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "缺少审核目标处理器");
        }
        handler.lockForDecision(ticket.getTargetId(), ticket.getTextSnapshot());
        var locked = tickets.lock(id);
        if (locked == null || locked.getStatus() != TicketStatus.PENDING) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "工单已处理");
        }
        if (approve) {
            handler.approve(ticket.getTargetId(), admin);
        } else {
            handler.reject(ticket.getTargetId(), admin, reason);
        }
        TicketStatus result = approve ? TicketStatus.APPROVED : TicketStatus.REJECTED;
        if (tickets.decide(id, result, admin, reason) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "工单已处理");
        }
        if (!ticket.getAuthorId().equals(admin)) {
            RelatedType relatedType = switch (ticket.getTargetType()) {
                case POST -> RelatedType.POST;
                case TASK -> RelatedType.TASK;
            };
            events.publishEvent(new NotificationRequested(ticket.getAuthorId(), NotificationType.CONTENT_REVIEWED,
                    "内容审核结果", approve ? "内容已通过审核" : reason, relatedType, ticket.getTargetId()));
        }
        return get(id);
    }

    @Override
    public AuthorReviewView latestForAuthor(UUID authorId, ContentTarget type, UUID targetId) {
        var result = tickets.latestForAuthor(authorId, type, targetId);
        if (result == null) {
            throw new BusinessException(ErrorCode.REPORT_NOT_FOUND, "没有可查看的内容审核记录");
        }
        return result;
    }

    @Override
    public ReviewTicket get(UUID id) {
        var ticket = tickets.selectById(id);
        if (ticket == null) {
            throw new BusinessException(ErrorCode.REPORT_NOT_FOUND, "审核工单不存在");
        }
        return ticket;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<ReviewTicket> list(TicketStatus status, ContentTarget type, int page, int size) {
        var rows = tickets.pageTickets(new Page<>(page, size), status, type);
        return new PagedResult<>(rows.getRecords(), page, size, rows.getTotal());
    }

    @Override
    public FileContent image(UUID ticketId, UUID fileId) {
        var ticket = get(ticketId);
        if (ticket.getFileIds() == null || !ticket.getFileIds().contains(fileId)) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }
        return files.read(fileId);
    }
}
