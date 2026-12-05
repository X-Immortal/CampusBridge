package com.campusbridge.core.task.dto.request;

import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.MatchingMode;
import com.campusbridge.core.task.enums.TaskCategory;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SaveTaskDraftRequest {
    public TaskCategory category;

    public MatchingMode matchingMode;

    @Size(max = 100, message = "title is too long")
    public String title;

    @Size(max = 2000, message = "description is too long")
    public String description;

    @Size(max = 50, message = "campus is too long")
    public String campus;

    @Size(max = 120, message = "location is too long")
    public String location;

    @Size(max = 120, message = "deliveryLocation is too long")
    public String deliveryLocation;

    public LocalDateTime deadline;

    public RewardType rewardType;

    @Size(max = 200, message = "rewardDescription is too long")
    public String rewardDescription;

    @Size(max = 500, message = "completionStandard is too long")
    public String completionStandard;

    public Boolean requiresProof;

    @Size(max = 300, message = "routeHint is too long")
    public String routeHint;

    @Positive(message = "rewardAmount must be positive")
    public Integer rewardAmount;

    @JsonIgnore
    @AssertTrue(message = "积分报酬须填写积分数额，其他报酬类型不填写")
    public boolean isRewardAmountConsistent() {
        return (rewardType == RewardType.POINTS) == (rewardAmount != null);
    }

    @JsonIgnore
    @AssertTrue(message = "线下报酬须填写说明")
    public boolean isRewardDescriptionConsistent() {
        return rewardType != RewardType.OFFLINE || rewardDescription != null && !rewardDescription.isBlank();
    }
}
