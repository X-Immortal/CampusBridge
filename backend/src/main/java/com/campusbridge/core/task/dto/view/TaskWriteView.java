package com.campusbridge.core.task.dto.view;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;

public record TaskWriteView(
        @JsonUnwrapped TaskView task,
        @Schema(ref = "#/components/schemas/PublicReputation") JsonNode requesterReputation,
        @Schema(ref = "#/components/schemas/PublicReputation") JsonNode providerReputation) {
    public TaskWriteView(TaskView task) {
        this(task, null, null);
    }
}
