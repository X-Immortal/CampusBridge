package com.campusbridge.account.service;

import com.campusbridge.account.dto.request.CreateVerificationRequest;
import com.campusbridge.account.dto.view.VerificationCancelledView;
import com.campusbridge.account.dto.view.VerificationDetail;
import com.campusbridge.account.dto.view.VerificationReviewView;
import com.campusbridge.account.dto.view.VerificationSubmissionView;
import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.enums.VerificationStatus;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.file.dto.view.FileContent;
import org.springframework.web.multipart.MultipartFile;

public interface VerificationService {
    VerificationSubmissionView submitImage(Long userId, CreateVerificationRequest request, MultipartFile file);
    FileContent readImage(Long userId, UserRole role, Long verificationId);
    VerificationCancelledView cancelPending(long userId, long verificationId);
    VerificationDetail getMyLatest(Long userId);
    PagedResult<VerificationDetail> listPending(int page, int size);
    PagedResult<VerificationDetail> list(VerificationStatus status, String keyword, int page, int size);
    VerificationReviewView review(Long adminUserId, Long verificationId, boolean approved, String rejectReason);
}
