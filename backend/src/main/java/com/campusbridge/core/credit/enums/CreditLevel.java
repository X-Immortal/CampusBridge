package com.campusbridge.core.credit.enums;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
@Schema(description = "由信用分确定的信用档位")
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
