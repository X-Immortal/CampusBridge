package com.campusbridge.discovery.dto.view;

import com.campusbridge.task.dto.view.TaskView;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "任务摘要和双方合作统计")
public record TaskListItemView(@JsonUnwrapped TaskView task, TaskReputation requesterReputation,
                               TaskReputation providerReputation) {
}
