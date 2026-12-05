package com.campusbridge.core.credit.enums;

public enum CreditLevel {
    EXCELLENT, GREAT, GOOD, FAIR, POOR;

    public static CreditLevel of(int score) {
        if (score >= 90) {
            return EXCELLENT;
        }
        if (score >= 80) {
            return GREAT;
        }
        if (score >= 70) {
            return GOOD;
        }
        if (score >= 60) {
            return FAIR;
        }
        return POOR;
    }
}
