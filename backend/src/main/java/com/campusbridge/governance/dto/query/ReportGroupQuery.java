package com.campusbridge.governance.dto.query;

import com.campusbridge.common.PageQuery;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.enums.ReportState;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReportGroupQuery extends PageQuery {
    private ReportState status = ReportState.PENDING;
    private ReportTarget targetType;
}
