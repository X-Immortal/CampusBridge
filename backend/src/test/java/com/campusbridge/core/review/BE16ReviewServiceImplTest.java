package com.campusbridge.core.review;

import com.campusbridge.core.common.ApiPaths;
import com.campusbridge.core.common.enums.NotificationType;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.FieldValidationException;
import com.campusbridge.core.common.contentcheck.ContentChecker;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.credit.enums.CreditEvent;
import com.campusbridge.core.credit.service.CreditLedger;
import com.campusbridge.core.review.dto.request.CreateReviewRequest;
import com.campusbridge.core.account.service.AccountReadService;
import com.campusbridge.core.task.dto.view.FulfillmentParticipants;
import com.campusbridge.core.task.service.TaskFulfillmentReadService;
import com.campusbridge.core.review.entity.Review;
import com.campusbridge.core.review.enums.RevieweeRole;
import com.campusbridge.core.review.mapper.ReviewMapper;
import com.campusbridge.core.review.service.impl.ReviewServiceImpl;
import com.campusbridge.core.task.enums.FulfillmentStatus;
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

class BE16ReviewServiceImplTest {
    private final ReviewMapper mapper = mock(ReviewMapper.class);
    private final TaskFulfillmentReadService fulfillments = mock(TaskFulfillmentReadService.class);
    private final CreditLedger ledger = mock(CreditLedger.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final ReviewServiceImpl service = new ReviewServiceImpl(mapper, fulfillments,
            mock(AccountReadService.class), new ContentChecker(), ledger, events, new ApiPaths("/api/v1"));

    @Test
    void ruledCompletionAllowsEitherParticipantToReviewTheirCounterparty() {
        when(fulfillments.participants(10, null)).thenReturn(
                new FulfillmentParticipants(7, 1, 2, FulfillmentStatus.DISPUTE_COMPLETED));
        when(mapper.insert(any(Review.class))).thenAnswer(call -> {
            ((Review) call.getArgument(0)).setId(30L);
            return 1;
        });
        var review = service.createReview(2L, 10L, new CreateReviewRequest(null, 4, "及时"));
        assertThat(review.getRevieweeId()).isEqualTo(1L);
        assertThat(review.getRevieweeRole()).isEqualTo(RevieweeRole.REQUESTER);
        assertThat(review.getFulfillmentId()).isEqualTo(7L);
        verify(ledger).apply(1L, 2L, CreditEvent.REVIEW_POSITIVE_4, 30L);
        verify(events).publishEvent(new NotificationRequested(1, NotificationType.REVIEW_RECEIVED, "收到履约评价",
                "对方给出了 4 星评价", RelatedType.FULFILLMENT, 7L));
    }

    @Test
    void onlyCompletedFulfillmentParticipantsCanReview() {
        var request = new CreateReviewRequest(null, 5, "公开文字");
        when(fulfillments.participants(10, null)).thenReturn(
                new FulfillmentParticipants(7, 1, 2, FulfillmentStatus.WITHDRAWN));
        assertThatThrownBy(() -> service.createReview(1L, 10L, request))
                .isInstanceOf(BusinessException.class).extracting("errorCode")
                .isEqualTo(ErrorCode.TASK_STATE_CONFLICT);
        assertThatThrownBy(() -> service.createReview(3L, 10L, request))
                .isInstanceOf(BusinessException.class).extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
        verifyNoInteractions(ledger, events);
    }

    @Test
    void invalidCommentAndRepeatedReviewHaveNoCreditOrNotificationEffects() {
        when(fulfillments.participants(10, null)).thenReturn(
                new FulfillmentParticipants(7, 1, 2, FulfillmentStatus.COMPLETED));
        assertThatThrownBy(() -> service.createReview(1L, 10L, new CreateReviewRequest(null, 2, " ")))
                .isInstanceOfSatisfying(FieldValidationException.class,
                        ex -> assertThat(ex.getField()).isEqualTo("comment"));
        assertThatThrownBy(() -> service.createReview(1L, 10L, new CreateReviewRequest(null, 5, "联系ＱＱ")))
                .isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(ErrorCode.CONTENT_BLOCKED);
        when(mapper.insert(any(Review.class))).thenThrow(new DuplicateKeyException("duplicate"));
        assertThatThrownBy(() -> service.createReview(1L, 10L, new CreateReviewRequest(null, 3, "")))
                .isInstanceOf(BusinessException.class).extracting("errorCode")
                .isEqualTo(ErrorCode.DUPLICATE_REVIEW);
        verifyNoInteractions(events, ledger);
    }
}
