package com.campusbridge.task.dto.query;

import com.campusbridge.common.page.PageQuery;
import com.campusbridge.task.enums.DisputeStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DisputeQuery extends PageQuery {
    private DisputeStatus status = DisputeStatus.OPEN;
}
