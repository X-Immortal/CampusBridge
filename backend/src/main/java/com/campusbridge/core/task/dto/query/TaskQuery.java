package com.campusbridge.core.task.dto.query;

import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskCategory;
import com.campusbridge.core.task.enums.TaskSort;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TaskQuery extends PageQuery {
    private String keyword;
    private TaskCategory category;
    private String campus;
    private RewardType rewardType;
    private Boolean requiresProof;
    private TaskSort sortBy = TaskSort.CREATED_AT_DESC;
}
