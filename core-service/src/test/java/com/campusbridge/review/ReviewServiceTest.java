package com.campusbridge.review;

import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.error.FieldValidationException;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.review.dto.request.CreateReviewRequest;
import com.campusbridge.review.entity.Review;
import com.campusbridge.review.enums.RevieweeRole;
import com.campusbridge.review.mapper.ReviewMapper;
import com.campusbridge.review.service.impl.ReviewServiceImpl;
import com.campusbridge.task.dto.view.TaskParticipants;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.service.TaskReadService;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ReviewServiceTest {
    private final ReviewMapper mapper = mock(ReviewMapper.class);
    private final TaskReadService tasks = mock(TaskReadService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final ReviewServiceImpl service = new ReviewServiceImpl(mapper, tasks,
            mock(AccountReadService.class), new ContentChecker(), events, new ApiPaths("/api/v1"));

    @Test
    void ruledCompletionAllowsEitherParticipantToReviewTheirCounterparty() {
        when(tasks.participants(org.mockito.ArgumentMatchers.eq(10L),
                    org.mockito.ArgumentMatchers.anyLong())).thenReturn(
                new TaskParticipants(10, 1, 2L, TaskStatus.COMPLETED));
        when(mapper.insert(any(Review.class))).thenAnswer(call -> {
            ((Review) call.getArgument(0)).setId(30L);
            return 1;
        });
        var review = service.createReview(2L, 10L, new CreateReviewRequest(4, "及时"));
        assertThat(review.getRevieweeId()).isEqualTo(1L);
        assertThat(review.getRevieweeRole()).isEqualTo(RevieweeRole.REQUESTER);
        verify(events).publishEvent(new NotificationRequested(1, NotificationType.REVIEW_RECEIVED, "收到合作评价",
                "对方给出了 4 星评价", RelatedType.TASK, 10L, 2L, null));
    }

    @Test
    void onlyCompletedTaskParticipantsCanReview() {
        var request = new CreateReviewRequest(5, "公开文字");
        when(tasks.participants(org.mockito.ArgumentMatchers.eq(10L),
                    org.mockito.ArgumentMatchers.anyLong())).thenReturn(
                new TaskParticipants(10, 1, 2L, TaskStatus.CANCELLED));
        assertThatThrownBy(() -> service.createReview(1L, 10L, request))
                .isInstanceOf(BusinessException.class).extracting("errorCode")
                .isEqualTo(ErrorCode.TASK_STATE_CONFLICT);
        assertThatThrownBy(() -> service.createReview(3L, 10L, request))
                .isInstanceOf(BusinessException.class).extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
        verifyNoInteractions(events);
    }

    @Test
    void invalidCommentAndRepeatedReviewHaveNoNotificationEffects() {
        when(tasks.participants(org.mockito.ArgumentMatchers.eq(10L),
                    org.mockito.ArgumentMatchers.anyLong())).thenReturn(
                new TaskParticipants(10, 1, 2L, TaskStatus.COMPLETED));
        assertThatThrownBy(() -> service.createReview(1L, 10L, new CreateReviewRequest(2, " ")))
                .isInstanceOfSatisfying(FieldValidationException.class,
                        ex -> assertThat(ex.getField()).isEqualTo("comment"));
        assertThatThrownBy(() -> service.createReview(1L, 10L, new CreateReviewRequest(5, "联系ＱＱ")))
                .isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(ErrorCode.CONTENT_BLOCKED);
        when(mapper.insert(any(Review.class))).thenThrow(new DuplicateKeyException("duplicate"));
        assertThatThrownBy(() -> service.createReview(1L, 10L, new CreateReviewRequest(3, "")))
                .isInstanceOf(BusinessException.class).extracting("errorCode")
                .isEqualTo(ErrorCode.DUPLICATE_REVIEW);
        verifyNoInteractions(events);
    }
}
