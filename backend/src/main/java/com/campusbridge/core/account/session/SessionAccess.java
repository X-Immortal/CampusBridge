package com.campusbridge.core.account.session;

public interface SessionAccess {
    boolean active(long userId, String sid);
}
