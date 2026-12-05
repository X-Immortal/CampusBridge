package com.campusbridge.core.account.dto.request;

public final class PasswordPolicy {
    public static final String PATTERN = "^(?=.*[a-zA-Z])(?=.*[0-9]).{8,32}$";

    private PasswordPolicy() {
    }
}
