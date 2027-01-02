package com.campusbridge.account.spi;

import com.campusbridge.account.mapper.UserProfileMapper;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.common.spi.ReportTargetHandler;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AccountReportHandler implements ReportTargetHandler {
    private final UserProfileMapper profiles;

    @Override
    public ReportTarget targetType() {
        return ReportTarget.USER;
    }

    @Override
    public Evidence snapshot(UUID targetId, UUID reporterId) {
        var profile = profiles.selectByUserId(targetId);
        if (profile == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        var fields = new LinkedHashMap<String, Object>();
        fields.put("nickname", profile.getNickname());
        fields.put("bio", profile.getBio());
        fields.put("campus", profile.getCampus());
        fields.put("college", profile.getCollege());
        fields.put("interestTags", profile.getInterestTags());
        fields.put("skillTags", profile.getSkillTags());
        fields.values().removeIf(java.util.Objects::isNull);
        return new Evidence(targetId, fields,
                profile.getAvatarFileId() == null ? List.of() : List.of(profile.getAvatarFileId()));
    }

    @Override
    public void punish(UUID targetId, UUID adminId, String reason) {
        // 治理服务根据裁决等级与禁用选项执行账号处分。
    }
}
