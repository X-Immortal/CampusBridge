package com.campusbridge.core.governance.enums;

import com.campusbridge.core.credit.enums.CreditEvent;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Severity {
    MINOR(CreditEvent.REPORT_MINOR), MODERATE(CreditEvent.REPORT_MODERATE), SEVERE(CreditEvent.REPORT_SEVERE);

    private final CreditEvent creditEvent;

    public boolean allowsAccountDisable() {
        return this == SEVERE;
    }
}
