package com.campusbridge.core.account.service;

public interface LoginThrottle {
    void checkIp(String ip);
    void checkAccount(String accountKey);
    void failed(String accountKey);
    void succeeded(String accountKey);
}
