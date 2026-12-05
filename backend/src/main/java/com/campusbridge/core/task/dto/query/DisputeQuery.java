package com.campusbridge.core.task.dto.query;

import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.task.enums.DisputeStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DisputeQuery extends PageQuery {
    private DisputeStatus status = DisputeStatus.OPEN;
}
