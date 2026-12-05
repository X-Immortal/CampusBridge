package com.campusbridge.core.credit.dto.view;

import com.campusbridge.core.credit.enums.CreditLevel;

public record CreditProfile(int score, CreditLevel level) {
}
