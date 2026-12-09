package com.campusbridge.review.dto.view;

import com.campusbridge.credit.enums.CreditLevel;

public record PublicReputation(long userId, boolean verified, CreditLevel creditLevel, int creditScore,
                               ReviewSummary reviewSummary) {
}
