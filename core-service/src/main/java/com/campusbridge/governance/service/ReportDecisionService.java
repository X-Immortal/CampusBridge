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
import java.util.UUID;

public interface ReportDecisionService {
    MyReport submit(UUID userId, CreateReport body);

    ModerationDecision dismiss(UUID reportId, UUID admin, DismissReportRequest request);

    ModerationDecision punish(UUID reportId, UUID admin, PunishReportRequest request);

    ContentReport get(UUID id);

    ReportView detail(UUID id);

    FileContent image(UUID id, UUID fileId);

    PagedResult<MyReport> mine(UUID userId, ReportState status, int page, int size);

    PagedResult<ContentReport> list(UUID reporter, ReportState status, ReportTarget type, UUID targetId,
                                    int page, int size);

    PagedResult<ReportGroup> groups(ReportState status, ReportTarget type, int page, int size);

    ReportDecisionView visibleDecision(UUID reportId, UUID viewer);

    ModerationDecision decision(UUID id);
}
