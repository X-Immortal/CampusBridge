package com.campusbridge.core.review.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.contentcheck.ContentChecker;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.credit.enums.CreditEvent;
import com.campusbridge.core.credit.service.CreditLedger;
import com.campusbridge.core.review.dto.request.CreateReviewRequest;
import com.campusbridge.core.review.dto.view.PublicReputation;
import com.campusbridge.core.review.dto.view.PublicReviewView;
import com.campusbridge.core.review.dto.view.ReviewSummary;
import com.campusbridge.core.review.entity.Review;
import com.campusbridge.core.review.enums.RevieweeRole;
import com.campusbridge.core.review.mapper.ReviewMapper;
import com.campusbridge.core.review.service.ReviewService;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Transactional
@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {
    private final ReviewMapper reviews;
    private final ContentChecker checker;
    private final CreditLedger credit;
    private final ApplicationEventPublisher events;

    @Override
    public Review createReview(Long reviewerId, Long taskId, CreateReviewRequest request) {
        if (reviewerId == null || taskId == null || request == null || request.getRating() == null) {
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR);
        }
        var fulfillment = reviews.forReview(taskId, request.getFulfillmentId());
        if (fulfillment == null) {
            throw new BusinessException(ErrorCode.TASK_001_NOT_FOUND);
        }
        boolean requester = fulfillment.requesterId() == reviewerId;
        if (!requester && fulfillment.providerId() != reviewerId) {
            throw new BusinessException(ErrorCode.TASK_003_PERMISSION_DENIED);
        }
        long recipient = requester ? fulfillment.providerId() : fulfillment.requesterId();
        if (request.getRevieweeId() == null || request.getRevieweeId() != recipient) {
            throw new BusinessException(ErrorCode.TASK_003_PERMISSION_DENIED, "仅可评价本次履约的对方");
        }
        if (fulfillment.status() != FulfillmentStatus.COMPLETED
                && fulfillment.status() != FulfillmentStatus.DISPUTE_COMPLETED) {
            throw new BusinessException(ErrorCode.TASK_002_INVALID_STATUS_TRANSITION, "履约尚未完成");
        }
        int rating = request.getRating();
        String comment = request.getComment();
        if (rating < 1 || rating > 5 || (rating <= 2 && (comment == null || comment.isBlank()))) {
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR, "评分须为 1～5 星，低分评价须填写原因");
        }
        var result = checker.check(ContentChecker.Mode.IMMEDIATE, comment);
        if (result.verdict() == ContentChecker.Verdict.REJECT) {
            throw new BusinessException(ErrorCode.CONTENT_001_BLOCKED, result.reason());
        }
        Review review = new Review();
        review.setTaskId(taskId);
        review.setFulfillmentId(fulfillment.id());
        review.setReviewerId(reviewerId);
        review.setRevieweeId(recipient);
        review.setRevieweeRole(requester ? RevieweeRole.PROVIDER : RevieweeRole.REQUESTER);
        review.setRating(rating);
        review.setComment(comment);
        review.setCreatedAt(LocalDateTime.now());
        try {
            if (reviews.insert(review) != 1) {
                throw new BusinessException(ErrorCode.COMMON_999_INTERNAL_ERROR, "评价保存失败");
            }
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.REVIEW_001_DUPLICATE_REVIEW);
        }
        var adjustment = switch (rating) {
            case 5 -> CreditEvent.REVIEW_POSITIVE_5;
            case 4 -> CreditEvent.REVIEW_POSITIVE_4;
            case 2 -> CreditEvent.REVIEW_NEGATIVE_2;
            case 1 -> CreditEvent.REVIEW_NEGATIVE_1;
            default -> null;
        };
        if (adjustment != null) {
            credit.apply(recipient, reviewerId, adjustment, review.getId());
        }
        events.publishEvent(new NotificationRequested(recipient, "REVIEW_RECEIVED", "收到履约评价",
                "对方给出了 " + rating + " 星评价", RelatedType.REVIEW, review.getId()));
        return review;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Review> listReviews(Long taskId, Long viewer) {
        if (taskId == null) {
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR);
        }
        return reviews.selectReadableForTask(taskId, viewer);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResult<PublicReviewView> publicReviews(long userId, int page, int size) {
        var result = reviews.publicReviews(new Page<>(page, size), userId);
        return new PagedResult<>(result.getRecords(), page, size, result.getTotal());
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewSummary publicSummary(long userId) {
        PublicReputation reputation = publicReputations(Set.of(userId)).get(userId);
        return reputation == null ? new ReviewSummary(0, 0, 0, 0, 0) : reputation.reviewSummary();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, PublicReputation> publicReputations(Set<Long> userIds) {
        return userIds.isEmpty() ? Map.of() : reviews.publicReputations(userIds);
    }
}
