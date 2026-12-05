package com.campusbridge.core.account.dto.request;

public final class Nicknames {
    public static final String FORMAT = "(?U)^(?!\\s)(?!.*\\s$)[^\\p{Cc}]+$";

    private Nicknames() {
    }
}
