package com.campusbridge.core.discovery.dto.view;

import com.campusbridge.core.file.dto.view.FileView;
import com.campusbridge.core.review.dto.view.ReviewView;
import com.campusbridge.core.task.dto.view.CompletionProofView;
import com.campusbridge.core.task.dto.view.CompletionSubmissionView;
import com.campusbridge.core.task.dto.view.FulfillmentView;
import com.campusbridge.core.task.dto.view.FulfillmentHistoryView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "任务与当前用户可读取的履约详情")
public record TaskDiscoveryDetailView(
        TaskListItemView task,
        CompletionProofView completionProof,
        List<FileView> attachments,
        List<FulfillmentHistoryView> history,
        List<ReviewView> reviews,
        List<FulfillmentView> fulfillments,
        Long selectedFulfillmentId,
        List<CompletionSubmissionView> submissions) {
}
