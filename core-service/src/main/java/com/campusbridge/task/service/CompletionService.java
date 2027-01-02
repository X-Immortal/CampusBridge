package com.campusbridge.task.service;

import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.task.entity.CompletionProof;
import java.util.List;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

public interface CompletionService {
    /**
     * 提交完成凭证
     * @param submitterId 提交者ID（必须是任务的provider）
     * @param taskId 任务ID
     * @param request 提交请求
     * @return 完成凭证
     */
    CompletionProof submitCompletionProof(UUID submitterId, UUID taskId, SubmitCompletionRequest request);

    CompletionProof submitCompletionProof(
            UUID submitterId, UUID taskId, SubmitCompletionRequest request, List<MultipartFile> files);

    FileContent readImage(UUID userId, UUID taskId, UUID proofId, UUID fileId);

    void confirmCompletion(UUID requesterId, UUID taskId, UUID proofId);

    void rejectCompletion(UUID requesterId, UUID taskId, UUID proofId, String reason);
}
