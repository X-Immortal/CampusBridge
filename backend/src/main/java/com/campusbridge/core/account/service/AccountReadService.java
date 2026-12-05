package com.campusbridge.core.account.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.core.account.entity.CampusVerification;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.enums.VerificationStatus;
import com.campusbridge.core.account.mapper.CampusVerificationMapper;
import com.campusbridge.core.account.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AccountReadService {
    private final UserMapper users;
    private final CampusVerificationMapper verifications;

    public boolean exists(long userId) {
        return users.selectSessionIdentity(userId) != null;
    }

    public boolean enabled(long userId) {
        var user = users.selectSessionIdentity(userId);
        return user != null && Integer.valueOf(1).equals(user.getEnabled());
    }

    public boolean isAdmin(long userId) {
        var user = users.selectSessionIdentity(userId);
        return user != null && Integer.valueOf(1).equals(user.getEnabled()) && user.getRole() == UserRole.ADMIN;
    }

    public boolean verified(long userId) {
        return verifications.exists(Wrappers.<CampusVerification>lambdaQuery()
                .eq(CampusVerification::getUserId, userId)
                .eq(CampusVerification::getStatus, VerificationStatus.VERIFIED));
    }
}
