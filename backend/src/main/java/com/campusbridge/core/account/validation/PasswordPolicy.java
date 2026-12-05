package com.campusbridge.core.account.validation;

public final class PasswordPolicy {
    public static final String PATTERN = "^(?=.*[a-zA-Z])(?=.*[0-9]).{8,32}$";

    private PasswordPolicy() {
    }
}
