package com.campusbridge.core.task.dto.request;

import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskCategory;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public class CreateTaskRequest extends SaveTaskDraftRequest {
    @Override
    @NotNull
    public TaskCategory getCategory() {
        return category;
    }

    @Override
    @NotBlank
    public String getTitle() {
        return title;
    }

    @Override
    @NotBlank
    public String getDescription() {
        return description;
    }

    @Override
    @NotBlank
    public String getCampus() {
        return campus;
    }

    @Override
    @NotBlank
    public String getLocation() {
        return location;
    }

    @Override
    @NotNull
    @Future
    public LocalDateTime getDeadline() {
        return deadline;
    }

    @Override
    @NotNull
    public RewardType getRewardType() {
        return rewardType;
    }

    @Override
    @NotBlank
    public String getCompletionStandard() {
        return completionStandard;
    }

    @Override
    @NotNull
    public Boolean getRequiresProof() {
        return requiresProof;
    }
}
