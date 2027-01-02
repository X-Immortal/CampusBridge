package com.campusbridge.account.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.entity.CampusVerification;
import com.campusbridge.account.enums.VerificationStatus;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CampusVerificationMapper extends BaseMapper<CampusVerification> {

    default CampusVerification selectLatestByUserId(UUID userId) {
        return selectOne(Wrappers.<CampusVerification>lambdaQuery()
                .eq(CampusVerification::getUserId, userId)
                .orderByDesc(CampusVerification::getCreatedAt, CampusVerification::getId).last("LIMIT 1"));
    }

    default boolean hasVerifiedSubmission(UUID userId) {
        return exists(Wrappers.<CampusVerification>lambdaQuery()
                .eq(CampusVerification::getUserId, userId)
                .eq(CampusVerification::getStatus, VerificationStatus.VERIFIED));
    }

    default Page<CampusVerification> selectPending(Page<CampusVerification> page) {
        return selectPage(page, Wrappers.<CampusVerification>lambdaQuery()
                .eq(CampusVerification::getStatus, VerificationStatus.PENDING)
                .orderByDesc(CampusVerification::getCreatedAt, CampusVerification::getId));
    }

    Page<CampusVerification> selectHistory(Page<CampusVerification> page, VerificationStatus status, String keyword);

    default int updatePending(CampusVerification entity) {
        return update(entity, Wrappers.<CampusVerification>lambdaUpdate()
                .eq(CampusVerification::getId, entity.getId())
                .eq(CampusVerification::getStatus, VerificationStatus.PENDING));
    }

    default int deletePending(UUID userId, UUID verificationId) {
        return delete(Wrappers.<CampusVerification>lambdaQuery()
                .eq(CampusVerification::getId, verificationId)
                .eq(CampusVerification::getUserId, userId)
                .eq(CampusVerification::getStatus, VerificationStatus.PENDING));
    }

}
