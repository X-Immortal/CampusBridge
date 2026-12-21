package com.campusbridge.governance.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.governance.dto.request.CreateReport;
import com.campusbridge.governance.dto.request.DismissReportRequest;
import com.campusbridge.governance.dto.request.PunishReportRequest;
import com.campusbridge.governance.dto.view.MyReport;
import com.campusbridge.governance.dto.view.ReportDecisionView;
import com.campusbridge.governance.dto.view.ReportGroup;
import com.campusbridge.governance.dto.view.ReportView;
import com.campusbridge.governance.entity.ContentReport;
import com.campusbridge.governance.entity.ModerationDecision;
import com.campusbridge.governance.enums.ReportState;

public interface ReportDecisionService {
    MyReport submit(long userId, CreateReport body);

    ModerationDecision dismiss(long reportId, long admin, DismissReportRequest request);

    ModerationDecision punish(long reportId, long admin, PunishReportRequest request);

    ContentReport get(long id);

    ReportView detail(long id);

    FileContent image(long id, long fileId);

    PagedResult<MyReport> mine(long userId, ReportState status, int page, int size);

    PagedResult<ContentReport> list(Long reporter, ReportState status, ReportTarget type, Long targetId,
                                    int page, int size);

    PagedResult<ReportGroup> groups(ReportState status, ReportTarget type, int page, int size);

    ReportDecisionView visibleDecision(long reportId, long viewer);

    ModerationDecision decision(long id);
}
