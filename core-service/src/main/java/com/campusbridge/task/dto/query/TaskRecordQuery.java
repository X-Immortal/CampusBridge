package com.campusbridge.task.dto.query;

import com.campusbridge.common.page.PageQuery;
import com.campusbridge.task.enums.RecordTimeSort;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TaskRecordQuery extends PageQuery {
    private String keyword;
    private RecordTimeSort sortBy = RecordTimeSort.NEWEST;
}
