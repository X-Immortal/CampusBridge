package com.campusbridge.governance.dto.query;

import com.campusbridge.common.page.PageQuery;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.enums.ReportState;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminReportQuery extends PageQuery {
    private ReportState status;
    private ReportTarget targetType;
    private UUID targetId;
}
