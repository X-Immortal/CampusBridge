package com.campusbridge.credit.dto.view;

import com.campusbridge.credit.enums.CreditLevel;

public record CreditProfile(int score, CreditLevel level) {
}
