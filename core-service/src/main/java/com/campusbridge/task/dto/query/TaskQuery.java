package com.campusbridge.task.dto.query;

import com.campusbridge.common.page.PageQuery;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskSort;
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
