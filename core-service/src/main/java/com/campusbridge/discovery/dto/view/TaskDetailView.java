package com.campusbridge.discovery.dto.view;

import com.campusbridge.task.dto.view.TaskRecordView;
import com.campusbridge.task.enums.TaskRole;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

public record TaskDetailView(@JsonUnwrapped TaskListItemView item, @Schema(enumAsRef = true) @Nullable TaskRole myRole,
                             @JsonUnwrapped @Nullable TaskRecordView record) {
}
