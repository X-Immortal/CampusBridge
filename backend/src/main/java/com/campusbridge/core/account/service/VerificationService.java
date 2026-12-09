package com.campusbridge.core.account.service;

import com.campusbridge.core.account.dto.request.CreateVerificationRequest;
import com.campusbridge.core.account.dto.view.VerificationCancelledView;
import com.campusbridge.core.account.dto.view.VerificationDetail;
import com.campusbridge.core.account.dto.view.VerificationReviewView;
import com.campusbridge.core.account.dto.view.VerificationSubmissionView;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.enums.VerificationStatus;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.file.dto.view.FileContent;
import org.springframework.web.multipart.MultipartFile;

public interface VerificationService {
    VerificationSubmissionView submitImage(Long userId, CreateVerificationRequest request, MultipartFile file);
    FileContent readImage(Long userId, UserRole role, Long verificationId);
    VerificationCancelledView cancelLatestPending(Long userId);
    VerificationDetail getMyLatest(Long userId);
    PagedResult<VerificationDetail> listPending(int page, int size);
    PagedResult<VerificationDetail> list(VerificationStatus status, String keyword, int page, int size);
    VerificationReviewView review(Long adminUserId, Long verificationId, boolean approved, String rejectReason);
}
