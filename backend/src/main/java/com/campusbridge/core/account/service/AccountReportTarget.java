package com.campusbridge.core.account.service;

import com.campusbridge.core.account.mapper.UserProfileMapper;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.common.spi.ReportTargetHandler;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AccountReportTarget implements ReportTargetHandler {
    private final UserProfileMapper profiles;
    private final AccountAdminService accounts;

    @Override
    public ReportTarget targetType() {
        return ReportTarget.USER;
    }

    @Override
    public Evidence snapshot(long targetId, long reporterId) {
        var profile = profiles.selectByUserId(targetId);
        if (profile == null) {
            throw new BusinessException(ErrorCode.USER_001_NOT_FOUND);
        }
        return new Evidence(targetId, Map.of("nickname", profile.getNickname(),
                "bio", profile.getBio() == null ? "" : profile.getBio()),
                profile.getAvatarFileId() == null ? List.of() : List.of(profile.getAvatarFileId()));
    }

    @Override
    public void punish(long targetId, long adminId, String reason) {
        accounts.disable(targetId);
    }
}
