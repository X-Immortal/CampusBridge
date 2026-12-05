package com.campusbridge.core.governance.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.file.dto.view.FileContent;
import com.campusbridge.core.governance.dto.request.CreateReport;
import com.campusbridge.core.governance.dto.view.MyReport;
import com.campusbridge.core.governance.dto.view.ReportGroup;
import com.campusbridge.core.governance.entity.ContentReport;
import com.campusbridge.core.governance.entity.ModerationDecision;
import com.campusbridge.core.governance.enums.ReportState;
import com.campusbridge.core.governance.enums.Severity;

public interface ReportDecisionService {
    MyReport submit(long userId, CreateReport body);

    ModerationDecision dismiss(long reportId, long admin, String decisionNote);

    ModerationDecision punish(long reportId, long admin, Severity severity, String decisionNote,
                              boolean disableAccount);

    ContentReport get(long id);

    FileContent image(long id, long fileId);

    PagedResult<MyReport> mine(long userId, ReportState status, int page, int size);

    PagedResult<ContentReport> list(Long reporter, ReportState status, ReportTarget type, Long targetId,
                                    int page, int size);

    PagedResult<ReportGroup> groups(ReportState status, ReportTarget type, int page, int size);

    ModerationDecision visibleDecision(long reportId, long viewer);

    ModerationDecision decision(long id);
}
