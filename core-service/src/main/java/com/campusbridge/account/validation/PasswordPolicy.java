package com.campusbridge.account.validation;

public final class PasswordPolicy {
    public static final String PATTERN = "^(?=.*[A-Za-z])(?=.*[0-9])[!-~]{8,32}$";

    private PasswordPolicy() {
    }
}
