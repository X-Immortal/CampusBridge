package com.campusbridge.support;

import com.github.f4b6a3.uuid.UuidCreator;
import java.util.UUID;

public final class TestIds {
    private TestIds() {
    }

    public static UUID newId() {
        return UuidCreator.getTimeOrderedEpoch();
    }

    public static UUID uid(long number) {
        return new UUID(0x0195000000007000L, Long.MIN_VALUE | number);
    }
}
