package com.campusbridge.discovery.dto.view;

import com.campusbridge.review.dto.view.PublicReputation;
import com.campusbridge.task.dto.view.TaskView;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "任务摘要、当前履约及参与者画像")
public record TaskListItemView(@JsonUnwrapped TaskView task, PublicReputation requesterReputation,
                               PublicReputation providerReputation) {
}
