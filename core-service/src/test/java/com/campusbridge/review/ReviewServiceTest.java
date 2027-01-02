package com.campusbridge.review;

import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.enums.NotificationType;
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
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.TestIds.uid;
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
        when(tasks.participants(org.mockito.ArgumentMatchers.eq(uid(10)),
                    any(UUID.class))).thenReturn(
                new TaskParticipants(uid(10), uid(1), uid(2), TaskStatus.COMPLETED));
        when(mapper.insert(any(Review.class))).thenAnswer(call -> {
            ((Review) call.getArgument(0)).setId(uid(30));
            return 1;
        });
        var review = service.createReview(uid(2), uid(10), new CreateReviewRequest(4, "及时"));
        assertThat(review.getRevieweeId()).isEqualTo(uid(1));
        assertThat(review.getRevieweeRole()).isEqualTo(RevieweeRole.REQUESTER);
        verify(events).publishEvent(new NotificationRequested(uid(1), NotificationType.REVIEW_RECEIVED, "收到合作评价",
                "对方给出了 4 星评价", RelatedType.TASK, uid(10), uid(2), null));
    }

    @Test
    void onlyCompletedTaskParticipantsCanReview() {
        var request = new CreateReviewRequest(5, "公开文字");
        when(tasks.participants(org.mockito.ArgumentMatchers.eq(uid(10)),
                    any(UUID.class))).thenReturn(
                new TaskParticipants(uid(10), uid(1), uid(2), TaskStatus.CANCELLED));
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> service.createReview(uid(1), uid(10), request));
        assertRejected(ErrorCode.ACCESS_DENIED, () -> service.createReview(uid(3), uid(10), request));
        verifyNoInteractions(events);
    }

    @Test
    void invalidCommentAndRepeatedReviewHaveNoNotificationEffects() {
        when(tasks.participants(org.mockito.ArgumentMatchers.eq(uid(10)),
                    any(UUID.class))).thenReturn(
                new TaskParticipants(uid(10), uid(1), uid(2), TaskStatus.COMPLETED));
        assertThatThrownBy(() -> service.createReview(uid(1), uid(10), new CreateReviewRequest(2, " ")))
                .isInstanceOfSatisfying(FieldValidationException.class,
                        ex -> assertThat(ex.getField()).isEqualTo("comment"));
        assertRejected(ErrorCode.CONTENT_BLOCKED,
                () -> service.createReview(uid(1), uid(10), new CreateReviewRequest(5, "联系ＱＱ")));
        when(mapper.insert(any(Review.class))).thenThrow(new DuplicateKeyException("duplicate"));
        assertRejected(ErrorCode.DUPLICATE_REVIEW, () -> service.createReview(uid(1), uid(10),
                new CreateReviewRequest(3, "")));
        verifyNoInteractions(events);
    }
}
