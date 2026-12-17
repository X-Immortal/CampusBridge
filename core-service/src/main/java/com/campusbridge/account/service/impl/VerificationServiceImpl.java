package com.campusbridge.account.service.impl;

import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.common.enums.NotificationType;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.account.dto.request.CreateVerificationRequest;
import com.campusbridge.account.dto.view.VerificationCancelledView;
import com.campusbridge.account.dto.view.VerificationReviewView;
import com.campusbridge.account.dto.view.VerificationSubmissionView;
import com.campusbridge.account.entity.CampusVerification;
import com.campusbridge.account.enums.VerificationStatus;
import com.campusbridge.account.mapper.CampusVerificationMapper;
import com.campusbridge.account.service.VerificationService;
import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.file.service.FileService;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.dto.view.FileContent;
import org.springframework.web.multipart.MultipartFile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Objects;

import com.campusbridge.account.dto.view.VerificationDetail;
import com.campusbridge.account.security.IdentityCipher;
import com.campusbridge.common.event.FirstVerificationApproved;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.spi.RelatedType;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VerificationServiceImpl implements VerificationService {
    private final CampusVerificationMapper campusVerificationMapper;
    private final UserMapper userMapper;
    private final FileService fileService;
    private final IdentityCipher cipher;
    private final ApplicationEventPublisher events;
    private final ApiPaths apiPaths;

    @Override
    @Transactional
    public VerificationSubmissionView submitImage(
            Long userId, CreateVerificationRequest request, MultipartFile file) {
        if (userMapper.selectByIdForUpdate(userId) == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        CampusVerification latest = campusVerificationMapper.selectLatestByUserId(userId);
        if (latest != null && latest.getStatus().blocksResubmission()) {
            throw new BusinessException(ErrorCode.VERIFICATION_SUBMISSION_NOT_ALLOWED);
        }
        CampusVerification entity = new CampusVerification();
        entity.setUserId(userId);
        entity.setRealNameCipher(cipher.encrypt(request.realName()));
        entity.setStudentNumberCipher(cipher.encrypt(request.studentNumber()));
        entity.setStudentNumberHash(cipher.index(request.studentNumber()));
        entity.setSchool(request.school());
        entity.setDepartment(request.department());
        entity.setStatus(VerificationStatus.PENDING);
        entity.setEvidenceFileId(fileService.save(userId, FilePurpose.VERIFICATION, file).getId());
        if (campusVerificationMapper.insert(entity) != 1) {
            throw new BusinessException(ErrorCode.VERIFICATION_SAVE_FAILED);
        }
        return new VerificationSubmissionView(entity.getId(), entity.getStatus(), userId, entity.getCreatedAt());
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
            throw new BusinessException(ErrorCode.VERIFICATION_NOT_FOUND, "认证材料图片不存在");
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
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<VerificationDetail> listPending(int page, int size) {
        var result = campusVerificationMapper.selectPending(new Page<>(page, size));
        return new PagedResult<>(result.getRecords().stream().map(this::detail).toList(),
                page, size, result.getTotal());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<VerificationDetail> list(VerificationStatus status, String keyword, int page, int size) {
        String filter = keyword == null || keyword.isBlank() ? null : keyword.strip();
        var result = campusVerificationMapper.selectHistory(Page.of(page, size), status, filter);
        return new PagedResult<>(result.getRecords().stream().map(this::detail).toList(),
                page, size, result.getTotal());
    }

    private VerificationDetail detail(CampusVerification row) {
        return new VerificationDetail(row.getId(), row.getUserId(), row.getStatus(),
                cipher.decrypt(row.getRealNameCipher()), cipher.decrypt(row.getStudentNumberCipher()),
                row.getSchool(), row.getDepartment(), apiPaths.verificationImage(row.getId()),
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
            events.publishEvent(new NotificationRequested(entity.getUserId(), NotificationType.VERIFICATION_REVIEWED,
                    "实名审核结果", approved ? "认证已通过" : rejectReason, RelatedType.VERIFICATION, verificationId));
        }
        return new VerificationReviewView(entity.getId(), entity.getStatus(),
                entity.getReviewerId(), entity.getReviewedAt());
    }

}
