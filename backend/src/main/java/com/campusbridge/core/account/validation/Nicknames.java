package com.campusbridge.core.account.validation;

public final class Nicknames {
    public static final String FORMAT = "(?U)^(?!\\s)(?!.*\\s$)[^\\p{Cc}]+$";

    private Nicknames() {
    }
}
