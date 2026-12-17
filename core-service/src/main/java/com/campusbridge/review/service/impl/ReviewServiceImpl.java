package com.campusbridge.review.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.error.FieldValidationException;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.review.dto.request.CreateReviewRequest;
import com.campusbridge.review.dto.view.PublicReputation;
import com.campusbridge.review.dto.view.PublicReviewView;
import com.campusbridge.review.dto.view.RatingSummary;
import com.campusbridge.review.dto.view.ReviewSummary;
import com.campusbridge.review.dto.view.ReviewView;
import com.campusbridge.review.entity.Review;
import com.campusbridge.review.enums.RevieweeRole;
import com.campusbridge.review.mapper.ReviewMapper;
import com.campusbridge.review.service.ReviewService;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.service.TaskReadService;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Transactional
@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {
    private final ReviewMapper reviews;
    private final TaskReadService tasks;
    private final AccountReadService accounts;
    private final ContentChecker checker;
    private final ApplicationEventPublisher events;
    private final ApiPaths apiPaths;

    @Override
    public Review createReview(Long reviewerId, Long taskId, CreateReviewRequest request) {
        var task = tasks.participants(taskId, reviewerId);
        boolean requester = reviewerId.equals(task.requesterId());
        if (!requester && !reviewerId.equals(task.providerId())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (task.status() != TaskStatus.COMPLETED) {
            throw new BusinessException(ErrorCode.TASK_STATE_CONFLICT, "任务尚未完成");
        }
        long recipient = requester ? task.providerId() : task.requesterId();
        int rating = request.rating();
        String comment = request.comment();
        if (rating <= 2 && (comment == null || comment.isBlank())) {
            throw new FieldValidationException("comment", "低分评价须填写原因");
        }
        var result = checker.check(ContentChecker.Mode.IMMEDIATE, comment);
        if (result.verdict() == ContentChecker.Verdict.REJECT) {
            throw new BusinessException(ErrorCode.CONTENT_BLOCKED, result.reason());
        }
        Review review = new Review();
        review.setTaskId(taskId);
        review.setReviewerId(reviewerId);
        review.setRevieweeId(recipient);
        review.setRevieweeRole(requester ? RevieweeRole.PROVIDER : RevieweeRole.REQUESTER);
        review.setRating(rating);
        review.setComment(comment);
        try {
            if (reviews.insert(review) != 1) {
                throw new BusinessException(ErrorCode.INTERNAL_ERROR, "评价保存失败");
            }
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.DUPLICATE_REVIEW);
        }
        events.publishEvent(new NotificationRequested(recipient, NotificationType.REVIEW_RECEIVED, "收到履约评价",
                "对方给出了 " + rating + " 星评价", RelatedType.TASK, taskId,
                reviewerId, null));
        return review;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<ReviewView> listReviews(long taskId, long viewer) {
        tasks.participants(taskId, viewer);
        return reviews.selectByTask(taskId).stream()
                .map(ReviewView::from).toList();
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<PublicReviewView> publicReviews(long userId, int page, int size) {
        requireUser(userId);
        var result = reviews.publicReviews(new Page<>(page, size), userId);
        return new PagedResult<>(result.getRecords().stream().map(row -> row.toView(apiPaths)).toList(),
                page, size, result.getTotal());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReviewSummary publicSummary(long userId) {
        requireUser(userId);
        PublicReputation reputation = publicReputations(Set.of(userId)).get(userId);
        return reputation.reviewSummary().withBreaches(tasks.breaches(userId));
    }

    private void requireUser(long userId) {
        if (!accounts.exists(userId)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<Long, PublicReputation> publicReputations(Set<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        var completed = tasks.completions(userIds);
        var profiles = new HashMap<Long, PublicReputation>();
        for (var row : reviews.ratings(userIds)) {
            var counts = completed.get(row.userId());
            var summary = new RatingSummary(row.averageRating(), counts.requester(), row.requesterPositiveRate(),
                    counts.provider(), row.providerPositiveRate(),
                    row.requesterReviewCount(), row.providerReviewCount());
            profiles.put(row.userId(), new PublicReputation(row.userId(), row.verified(), summary));
        }
        return profiles;
    }
}
