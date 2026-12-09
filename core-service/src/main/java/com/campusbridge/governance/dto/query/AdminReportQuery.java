package com.campusbridge.governance.dto.query;

import com.campusbridge.common.PageQuery;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.enums.ReportState;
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
