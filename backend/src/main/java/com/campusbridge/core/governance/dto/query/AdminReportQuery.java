package com.campusbridge.core.governance.dto.query;

import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.governance.enums.ReportState;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminReportQuery extends PageQuery {
    private ReportState status;
    private ReportTarget targetType;
    @Positive
    private Long targetId;
}
