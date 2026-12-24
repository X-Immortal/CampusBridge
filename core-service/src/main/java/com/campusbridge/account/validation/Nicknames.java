package com.campusbridge.account.validation;

public final class Nicknames {
    private static final String SPACE = "[\\s\\u00a0\\u1680\\u2000-\\u200a\\u2028\\u2029\\u202f\\u205f\\u3000\\ufeff]";
    public static final int MAX_LENGTH = 20;
    public static final String FORMAT = "^(?!" + SPACE + ")(?![\\s\\S]*" + SPACE + "$)[^\\x00-\\x1f\\x7f-\\x9f]+$";

    private Nicknames() {
    }
}
