package com.campusbridge.core.credit.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CreditLevel {
    EXCELLENT(90), GREAT(80), GOOD(70), FAIR(60), POOR(0);

    private final int minScore;

    public static CreditLevel of(int score) {
        for (CreditLevel level : values()) {
            if (score >= level.minScore) {
                return level;
            }
        }
        return POOR;
    }
}
