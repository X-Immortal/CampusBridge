package com.campusbridge.core.account.service;

public interface AccountReadService {
    boolean exists(long userId);
    boolean enabled(long userId);
    boolean isAdmin(long userId);
    boolean verified(long userId);
}
