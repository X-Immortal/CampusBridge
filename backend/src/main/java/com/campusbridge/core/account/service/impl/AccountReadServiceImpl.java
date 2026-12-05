package com.campusbridge.core.account.service.impl;

import com.campusbridge.core.account.mapper.CampusVerificationMapper;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.account.service.AccountReadService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AccountReadServiceImpl implements AccountReadService {
    private final UserMapper users;
    private final CampusVerificationMapper verifications;

    @Override
    public boolean exists(long userId) {
        return users.selectSessionIdentity(userId) != null;
    }

    @Override
    public boolean enabled(long userId) {
        var user = users.selectSessionIdentity(userId);
        return user != null && Integer.valueOf(1).equals(user.getEnabled());
    }

    @Override
    public boolean verified(long userId) {
        return verifications.hasVerifiedSubmission(userId);
    }
}
