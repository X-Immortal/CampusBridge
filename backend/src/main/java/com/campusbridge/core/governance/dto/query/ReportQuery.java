package com.campusbridge.core.governance.dto.query;

import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.governance.enums.ReportState;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReportQuery extends PageQuery {
    private ReportState status;
}
