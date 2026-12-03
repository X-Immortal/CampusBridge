package com.campusbridge.core.review.service.impl;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.review.dto.request.CreateReviewRequest;
import com.campusbridge.core.review.entity.Review;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.review.mapper.ReviewMapper;
import com.campusbridge.core.task.mapper.TaskMapper;
import com.campusbridge.core.task.service.TaskNotificationService;
import com.campusbridge.core.review.service.ReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Transactional
@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private final ReviewMapper reviewMapper;
    private final TaskMapper taskMapper;
    private final TaskNotificationService notificationService;

    @Override
    public Review createReview(Long reviewerId, Long taskId, CreateReviewRequest request) {
        if (reviewerId == null || taskId == null) {
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR,
                    "reviewerId and taskId are required");
        }

        Task task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException(ErrorCode.TASK_001_NOT_FOUND);
        }

        TaskStatus taskStatus = task.getStatus();
        if (taskStatus != TaskStatus.COMPLETED && taskStatus != TaskStatus.REVIEWED) {
            throw new BusinessException(ErrorCode.TASK_002_INVALID_STATUS_TRANSITION,
                    "Only completed tasks can be reviewed");
        }

        boolean isRequester = reviewerId.equals(task.getRequesterId());
        boolean isProvider = task.getProviderId() != null && reviewerId.equals(task.getProviderId());
        if (!isRequester && !isProvider) {
            throw new BusinessException(ErrorCode.TASK_003_PERMISSION_DENIED,
                    "Only task participants can review");
        }

        Long otherParticipantId = isRequester ? task.getProviderId() : task.getRequesterId();
        if (!request.getRevieweeId().equals(otherParticipantId)) {
            throw new BusinessException(ErrorCode.TASK_003_PERMISSION_DENIED,
                    "Only the other task participant can be reviewed");
        }

        List<Review> existingReviews = reviewMapper.selectByTaskId(taskId);
        boolean alreadyReviewed = existingReviews.stream()
                .anyMatch(r -> r.getTaskId().equals(taskId) && r.getReviewerId().equals(reviewerId));
        if (alreadyReviewed) {
            throw new BusinessException(ErrorCode.REVIEW_001_DUPLICATE_REVIEW);
        }

        Review review = new Review();
        review.setTaskId(taskId);
        review.setReviewerId(reviewerId);
        review.setRevieweeId(request.getRevieweeId());
        review.setRating(request.getRating());
        review.setComment(request.getComment());
        review.setCreatedAt(LocalDateTime.now());

        try {
            if (reviewMapper.insert(review) != 1) {
                throw new BusinessException(ErrorCode.COMMON_999_INTERNAL_ERROR,
                        "Failed to create review");
            }
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.REVIEW_001_DUPLICATE_REVIEW);
        }

        notificationService.notifyTaskReviewCreated(task, review, reviewerId);

        return review;
    }

    @Override
    public List<Review> listReviews(Long taskId) {
        if (taskId == null) {
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR,
                    "taskId is required");
        }

        Task task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException(ErrorCode.TASK_001_NOT_FOUND);
        }

        return reviewMapper.selectByTaskId(taskId);
    }

    @Override
    public List<Review> listReviewsByUser(Long userId) {
        if (userId == null) {
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR,
                    "userId is required");
        }
        return reviewMapper.selectByRevieweeId(userId);
    }
}
