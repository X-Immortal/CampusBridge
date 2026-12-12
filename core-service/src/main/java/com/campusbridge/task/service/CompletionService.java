package com.campusbridge.task.service;

import com.campusbridge.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.task.entity.CompletionProof;
import com.campusbridge.task.dto.view.TaskView;

import com.campusbridge.file.dto.view.FileContent;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

public interface CompletionService {
    /**
     * 提交完成凭证
     * @param submitterId 提交者ID（必须是任务的provider）
     * @param taskId 任务ID
     * @param request 提交请求
     * @return 完成凭证
     */
    CompletionProof submitCompletionProof(Long submitterId, Long taskId, SubmitCompletionRequest request);

    CompletionProof submitCompletionProof(
            Long submitterId, Long taskId, SubmitCompletionRequest request, List<MultipartFile> files);

    FileContent readImage(Long userId, Long taskId, Long proofId, Long fileId);

    void confirmCompletion(long requesterId, long taskId, long fulfillmentId, long proofId);

    void rejectCompletion(long requesterId, long taskId, long fulfillmentId, long proofId, String reason);

    TaskView withdrawFromTask(Long providerId, Long taskId, String reason);
}
