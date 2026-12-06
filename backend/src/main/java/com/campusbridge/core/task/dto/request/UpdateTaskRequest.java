package com.campusbridge.core.task.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

@Schema(description = "招募中或审核驳回的任务可编辑字段")
public record UpdateTaskRequest(
        @NotBlank @Size(min = 1, max = 100) String title,
        @NotBlank @Size(min = 1, max = 2000) String description,
        @NotBlank @Size(min = 1, max = 50) String campus,
        @NotBlank @Size(min = 1, max = 120) String location,
        @Size(max = 120) String deliveryLocation,
        @Size(max = 300) String routeHint,
        @NotNull @Future LocalDateTime deadline,
        @Schema(types = {"string", "null"}, description = "线下报酬正式提交时须填写说明，其他类型可留空")
        @Size(max = 200) String rewardDescription,
        @NotBlank @Size(min = 1, max = 500) String completionStandard,
        @NotNull Boolean requiresProof) {
}
