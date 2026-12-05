package com.campusbridge.core.credit.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CreditEvent {
    FIRST_VERIFIED(5, CreditSourceType.VERIFICATION, "首次实名认证通过"),
    FULFILLMENT_COMPLETED_PROVIDER(4, CreditSourceType.FULFILLMENT, "完成接单履约"),
    FULFILLMENT_COMPLETED_REQUESTER(2, CreditSourceType.FULFILLMENT, "完成发布方履约"),
    REVIEW_POSITIVE_5(3, CreditSourceType.REVIEW, "收到五星好评"),
    REVIEW_POSITIVE_4(1, CreditSourceType.REVIEW, "收到四星好评"),
    REVIEW_NEGATIVE_2(-4, CreditSourceType.REVIEW, "收到二星评价"),
    REVIEW_NEGATIVE_1(-8, CreditSourceType.REVIEW, "收到一星评价"),
    PROVIDER_LATE_WITHDRAW(-6, CreditSourceType.FULFILLMENT, "超过冷静期退出履约"),
    DISPUTE_BREACH(-15, CreditSourceType.DISPUTE, "履约争议裁决违约"),
    REPORT_MINOR(-10, CreditSourceType.MODERATION_DECISION, "轻微违规处分"),
    REPORT_MODERATE(-20, CreditSourceType.MODERATION_DECISION, "一般违规处分"),
    REPORT_SEVERE(-35, CreditSourceType.MODERATION_DECISION, "严重违规处分");

    private final int delta;
    private final CreditSourceType source;
    private final String reason;

    public boolean isCompletion() {
        return this == FULFILLMENT_COMPLETED_PROVIDER || this == FULFILLMENT_COMPLETED_REQUESTER;
    }

    public boolean isPositiveReview() {
        return this == REVIEW_POSITIVE_5 || this == REVIEW_POSITIVE_4;
    }

    public static CreditEvent forRating(int rating) {
        return switch (rating) {
            case 5 -> REVIEW_POSITIVE_5;
            case 4 -> REVIEW_POSITIVE_4;
            case 3 -> null;
            case 2 -> REVIEW_NEGATIVE_2;
            case 1 -> REVIEW_NEGATIVE_1;
            default -> throw new IllegalArgumentException("评分须在 1 至 5 之间");
        };
    }
}
