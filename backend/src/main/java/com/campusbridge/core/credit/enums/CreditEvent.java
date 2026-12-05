package com.campusbridge.core.credit.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CreditEvent {
    FIRST_VERIFIED(5, "VERIFICATION", "首次实名认证通过"),
    FULFILLMENT_COMPLETED_PROVIDER(4, "FULFILLMENT", "完成接单履约"),
    FULFILLMENT_COMPLETED_REQUESTER(2, "FULFILLMENT", "完成发布方履约"),
    REVIEW_POSITIVE_5(3, "REVIEW", "收到五星好评"),
    REVIEW_POSITIVE_4(1, "REVIEW", "收到四星好评"),
    REVIEW_NEGATIVE_2(-4, "REVIEW", "收到二星评价"),
    REVIEW_NEGATIVE_1(-8, "REVIEW", "收到一星评价"),
    PROVIDER_LATE_WITHDRAW(-6, "FULFILLMENT", "超过冷静期退出履约"),
    DISPUTE_BREACH(-15, "DISPUTE", "履约争议裁决违约"),
    REPORT_MINOR(-10, "MODERATION_DECISION", "轻微违规处分"),
    REPORT_MODERATE(-20, "MODERATION_DECISION", "一般违规处分"),
    REPORT_SEVERE(-35, "MODERATION_DECISION", "严重违规处分");

    private final int delta;
    private final String source;
    private final String reason;
}
