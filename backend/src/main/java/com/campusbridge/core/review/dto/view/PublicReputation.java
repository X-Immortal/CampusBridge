package com.campusbridge.core.review.dto.view;

import com.campusbridge.core.credit.enums.CreditLevel;

public record PublicReputation(long userId, boolean verified, CreditLevel creditLevel, int creditScore,
                               ReviewSummary reviewSummary) {
}
