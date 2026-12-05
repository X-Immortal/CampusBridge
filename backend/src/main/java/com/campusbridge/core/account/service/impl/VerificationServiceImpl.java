package com.campusbridge.core.account.service.impl;


import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.account.dto.request.CreateVerificationRequest;
import com.campusbridge.core.account.dto.view.VerificationCancelledView;
import com.campusbridge.core.account.dto.view.VerificationReviewView;
import com.campusbridge.core.account.dto.view.VerificationSubmissionView;
import com.campusbridge.core.account.entity.CampusVerification;
import com.campusbridge.core.account.enums.VerificationStatus;
import com.campusbridge.core.account.mapper.CampusVerificationMapper;
import com.campusbridge.core.account.service.VerificationService;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.file.enums.FilePurpose;
import com.campusbridge.core.file.dto.FileContent;
import org.springframework.web.multipart.MultipartFile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import com.campusbridge.core.account.dto.view.VerificationDetail;
import com.campusbridge.core.account.security.IdentityCipher;
import com.campusbridge.core.common.event.FirstVerificationApproved;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.RelatedType;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VerificationServiceImpl implements VerificationService {
    private final CampusVerificationMapper campusVerificationMapper;
    private final UserMapper userMapper;
    private final FileService fileService;
    private final IdentityCipher cipher;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional
    public VerificationSubmissionView submitImage(
            Long userId, CreateVerificationRequest request, List<MultipartFile> files) {
        if (userId == null || request == null || files == null || files.size() != 1) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Submit exactly one verification image");
        }
        if (userMapper.selectByIdForUpdate(userId) == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        CampusVerification latest = campusVerificationMapper.selectLatestByUserId(userId);
        if (latest != null && (latest.getStatus() == VerificationStatus.PENDING
                || latest.getStatus() == VerificationStatus.VERIFIED)) {
            throw new BusinessException(ErrorCode.VERIFICATION_SUBMISSION_NOT_ALLOWED);
        }
        CampusVerification entity = new CampusVerification();
        entity.setUserId(userId);
        entity.setCreatedAt(LocalDateTime.now());
        entity.setRealNameCipher(cipher.encrypt(request.realName));
        entity.setStudentNumberCipher(cipher.encrypt(request.studentNumber));
        entity.setStudentNumberHash(cipher.index(request.studentNumber));
        entity.setSchool(request.school);
        entity.setDepartment(request.department);
        entity.setStatus(VerificationStatus.PENDING);
        entity.setEvidenceFileId(fileService.save(userId, FilePurpose.VERIFICATION, files.get(0)).getId());
        if (campusVerificationMapper.insert(entity) != 1) {
            throw new BusinessException(ErrorCode.VERIFICATION_SAVE_FAILED);
        }
        return new VerificationSubmissionView(entity.getId(), entity.getStatus(), userId, entity.getCreatedAt(), null);
    }

    @Override
    public FileContent readImage(Long userId, UserRole role, Long verificationId) {
        CampusVerification entity = campusVerificationMapper.selectById(verificationId);
        if (entity == null) {
            throw new BusinessException(ErrorCode.VERIFICATION_NOT_FOUND);
        }
        if (userId == null || (!userId.equals(entity.getUserId()) && role != UserRole.ADMIN)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (entity.getEvidenceFileId() == null) {
            throw new BusinessException(ErrorCode.VERIFICATION_NOT_FOUND, "Verification image not found");
        }
        return fileService.read(entity.getEvidenceFileId());
    }

    @Override
    @Transactional
    public VerificationCancelledView cancelLatestPending(Long userId) {
        if (userId == null) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }

        CampusVerification latest = campusVerificationMapper.selectLatestByUserId(userId);
        if (latest == null) {
            throw new BusinessException(ErrorCode.VERIFICATION_NOT_FOUND);
        }
        if (latest.getStatus() != VerificationStatus.PENDING) {
            throw new BusinessException(ErrorCode.VERIFICATION_CANCELLATION_NOT_ALLOWED);
        }

        int affected = campusVerificationMapper.deletePendingById(latest.getId());
        if (affected <= 0) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }

        return new VerificationCancelledView(true, latest.getId());
    }

    @Override
    public VerificationDetail getMyLatest(Long userId) {
        var row = campusVerificationMapper.selectLatestByUserId(userId);
        return row == null ? null : detail(row);
    }

    @Override
    public PagedResult<VerificationDetail> listPending(int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        var result = campusVerificationMapper.selectPage(new Page<>(safePage, safeSize),
                Wrappers.<CampusVerification>lambdaQuery().eq(CampusVerification::getStatus, VerificationStatus.PENDING)
                        .orderByDesc(CampusVerification::getCreatedAt, CampusVerification::getId));
        return new PagedResult<>(result.getRecords().stream().map(this::detail).toList(),
                safePage, safeSize, result.getTotal());
    }

    private VerificationDetail detail(CampusVerification row) {
        return new VerificationDetail(row.getId(), row.getUserId(), row.getStatus(),
                cipher.decrypt(row.getRealNameCipher()), cipher.decrypt(row.getStudentNumberCipher()),
                row.getSchool(), row.getDepartment(), "/api/v1/verifications/" + row.getId() + "/image",
                row.getRejectReason(), row.getReviewerId(), row.getCreatedAt(), row.getReviewedAt());
    }

    @Override
    @Transactional
    public VerificationReviewView review(Long adminUserId, Long verificationId, boolean approved, String rejectReason) {
        if (adminUserId == null || verificationId == null) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }

        CampusVerification entity = campusVerificationMapper.selectById(verificationId);
        if (entity == null) {
            throw new BusinessException(ErrorCode.VERIFICATION_NOT_FOUND);
        }
        if (entity.getStatus() != VerificationStatus.PENDING) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }

        entity.setReviewerId(adminUserId);
        entity.setReviewedAt(LocalDateTime.now());
        if (approved) {
            entity.setStatus(VerificationStatus.VERIFIED);
            entity.setRejectReason(null);
        } else {
            entity.setStatus(VerificationStatus.REJECTED);
            if (rejectReason == null || rejectReason.isBlank() || rejectReason.length() > 200) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "请输入至多 200 字的驳回原因");
            }
            entity.setRejectReason(rejectReason);
        }

        int affected;
        try {
            affected = campusVerificationMapper.updatePending(entity);
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(ErrorCode.STUDENT_NUMBER_ALREADY_VERIFIED);
        }
        if (affected <= 0) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }

        if (approved) {
            events.publishEvent(new FirstVerificationApproved(entity.getUserId(), verificationId));
        }
        if (!Objects.equals(adminUserId, entity.getUserId())) {
            events.publishEvent(new NotificationRequested(entity.getUserId(), "VERIFICATION_REVIEWED", "实名审核结果",
                    approved ? "认证已通过" : rejectReason, RelatedType.VERIFICATION, verificationId));
        }
        return new VerificationReviewView(entity.getId(), entity.getStatus(),
                entity.getReviewerId(), entity.getReviewedAt());
    }

}
