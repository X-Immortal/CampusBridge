package com.campusbridge.core.account.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.account.dto.request.ConfirmEmailVerificationRequest;
import com.campusbridge.core.account.dto.request.CreateVerificationRequest;
import com.campusbridge.core.account.dto.view.VerificationCancelledView;
import com.campusbridge.core.account.dto.view.VerificationReviewView;
import com.campusbridge.core.account.dto.view.VerificationSubmissionView;
import com.campusbridge.core.account.entity.CampusVerification;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.file.dto.FileContent;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

public interface VerificationService {
    VerificationSubmissionView submit(Long userId, CreateVerificationRequest request);

    VerificationSubmissionView submitImage(Long userId, CreateVerificationRequest request, List<MultipartFile> files);

    FileContent readImage(Long userId, UserRole role, Long verificationId);

    VerificationSubmissionView confirmEmail(Long userId, ConfirmEmailVerificationRequest request);

    VerificationSubmissionView resendEmailCode(Long userId);

    VerificationCancelledView cancelLatestPending(Long userId);

    CampusVerification getMyLatest(Long userId);

    PagedResult<CampusVerification> listPending(int page, int size);

    VerificationReviewView review(Long adminUserId, Long verificationId, boolean approved, String rejectReason);
}
