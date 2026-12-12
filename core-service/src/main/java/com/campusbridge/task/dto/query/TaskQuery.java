package com.campusbridge.task.dto.query;

import com.campusbridge.common.page.PageQuery;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskSort;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TaskQuery extends PageQuery {
    private String keyword;
    private TaskCategory category;
    @Size(max = 50)
    private String campus;
    private RewardType rewardType;
    private TaskSort sortBy = TaskSort.CREATED_AT_DESC;
}
