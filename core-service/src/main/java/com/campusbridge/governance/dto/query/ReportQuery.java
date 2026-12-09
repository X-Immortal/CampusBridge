package com.campusbridge.governance.dto.query;

import com.campusbridge.common.PageQuery;
import com.campusbridge.governance.enums.ReportState;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReportQuery extends PageQuery {
    private ReportState status;
}
