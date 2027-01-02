package com.campusbridge.governance.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.service.AccountAdminService;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.common.spi.ReportTargetHandler;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.file.service.FileService;
import com.campusbridge.governance.dto.ReportScope;
import com.campusbridge.governance.dto.request.CreateReport;
import com.campusbridge.governance.dto.request.DismissReportRequest;
import com.campusbridge.governance.dto.request.PunishReportRequest;
import com.campusbridge.governance.dto.view.MyReport;
import com.campusbridge.governance.dto.view.ReportDecisionView;
import com.campusbridge.governance.dto.view.ReportGroup;
import com.campusbridge.governance.dto.view.ReportView;
import com.campusbridge.governance.entity.ContentReport;
import com.campusbridge.governance.entity.ModerationDecision;
import com.campusbridge.governance.enums.DecisionAction;
import com.campusbridge.governance.enums.ReportState;
import com.campusbridge.governance.enums.Severity;
import com.campusbridge.governance.mapper.ContentReportMapper;
import com.campusbridge.governance.mapper.DecisionMapper;
import com.campusbridge.governance.service.ReportDecisionService;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportDecisionServiceImpl implements ReportDecisionService {
    private final ContentReportMapper reports;
    private final DecisionMapper decisions;
    private final Map<ReportTarget, ReportTargetHandler> handlers;
    private final FileService files;
    private final AccountAdminService accounts;
    private final ApplicationEventPublisher events;

    public ReportDecisionServiceImpl(ContentReportMapper reports, DecisionMapper decisions,
                                 List<ReportTargetHandler> handlers, FileService files,
                                 AccountAdminService accounts, ApplicationEventPublisher events) {
        this.reports = reports;
        this.decisions = decisions;
        this.handlers = handlers.stream().collect(Collectors.toUnmodifiableMap(ReportTargetHandler::targetType,
                Function.identity()));
        this.files = files;
        this.accounts = accounts;
        this.events = events;
    }

    @Transactional
    @Override
    public MyReport submit(UUID userId, CreateReport body) {
        var evidence = handler(body.targetType()).snapshot(body.targetId(), userId);
        if (evidence.ownerId().equals(userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "不能举报本人或本人发布的内容");
        }
        files.lockEvidenceFiles(evidence.fileIds());
        var row = new ContentReport();
        row.setReporterId(userId);
        row.setTargetType(body.targetType());
        row.setTargetId(body.targetId());
        row.setReason(body.reason());
        row.setDescription(body.description());
        row.setTargetOwnerId(evidence.ownerId());
        row.setEvidenceSnapshot(evidence.content());
        row.setEvidenceFileIds(evidence.fileIds());
        row.setStatus(ReportState.PENDING);
        if (reports.insert(row) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
        return MyReport.from(row);
    }

    @Transactional
    @Override
    public ModerationDecision dismiss(UUID reportId, UUID admin, DismissReportRequest request) {
        String decisionNote = request.decisionNote();
        String note = decisionNote == null || decisionNote.isBlank() ? "举报未成立" : decisionNote;
        return resolve(reportId, admin, request.scope(), DecisionAction.DISMISSED, null, note, false, null);
    }

    @Transactional
    @Override
    public ModerationDecision punish(UUID reportId, UUID admin, PunishReportRequest request) {
        if (request.disableAccount() && !request.severity().allowsAccountDisable()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "仅严重违规可封禁账号");
        }
        if (request.disableDays() != null && !request.disableAccount()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "指定封禁天数时须同时封禁账号");
        }
        return resolve(reportId, admin, request.scope(), DecisionAction.PUNISHED, request.severity(),
                request.decisionNote(), request.disableAccount(), request.disableDays());
    }

    private ModerationDecision resolve(UUID reportId, UUID admin, ReportScope scope, DecisionAction action,
                                       Severity severity,
                                       String decisionNote, boolean disableAccount, Integer disableDays) {
        var report = get(reportId);
        List<UUID> pending = reports.lockPending(report.getTargetType(), report.getTargetId());
        if (!pending.contains(reportId)) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "举报已经结案");
        }
        if (pending.size() != scope.reportCount()
                || !pending.get(pending.size() - 1).equals(scope.latestReportId())) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "待处理举报已变化，请重新核对举报范围与证据");
        }
        boolean punish = action == DecisionAction.PUNISHED;
        var decision = new ModerationDecision();
        decision.setTargetType(report.getTargetType());
        decision.setTargetId(report.getTargetId());
        decision.setHandlerId(admin);
        decision.setAction(action);
        decision.setDecisionNote(decisionNote);
        decision.setSeverity(severity);
        decision.setTargetUserId(report.getTargetOwnerId());
        decision.setAccountDisabled(disableAccount);
        decision.setHandledAt(LocalDateTime.now());
        if (punish) {
            handler(report.getTargetType()).punish(report.getTargetId(), admin, decisionNote);
            if (disableAccount) {
                int reasonLength = Math.min(200, decisionNote.codePointCount(0, decisionNote.length()));
                String reason = decisionNote.substring(0, decisionNote.offsetByCodePoints(0, reasonLength));
                accounts.disable(report.getTargetOwnerId(), disableDays, reason);
            }
        }
        if (decisions.insert(decision) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
        var group = reports.selectByIds(pending);
        ReportState result = punish ? ReportState.PUNISHED : ReportState.DISMISSED;
        int changed = reports.settlePending(pending, result, decision.getId(), decision.getHandledAt());
        if (changed != pending.size()) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
        var notified = new HashSet<UUID>();
        for (var row : group) {
            if (!row.getReporterId().equals(admin) && notified.add(row.getReporterId())) {
                notify(row.getReporterId(), row.getId(), decision.getDecisionNote());
            }
        }
        if (punish && !report.getTargetOwnerId().equals(admin) && notified.add(report.getTargetOwnerId())) {
            notify(report.getTargetOwnerId(), reportId, decision.getDecisionNote());
        }
        return decision;
    }

    private void notify(UUID receiverId, UUID reportId, String note) {
        events.publishEvent(new NotificationRequested(receiverId, NotificationType.REPORT_RESOLVED,
                "举报处置结果", note, RelatedType.REPORT, reportId));
    }

    private ReportTargetHandler handler(ReportTarget type) {
        var result = handlers.get(type);
        if (result == null) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "不支持的举报对象");
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReportView detail(UUID id) {
        var row = get(id);
        var scope = row.getStatus() == ReportState.PENDING
                ? reports.pendingScope(row.getTargetType(), row.getTargetId()) : null;
        return ReportView.from(row, scope);
    }

    @Override
    public ContentReport get(UUID id) {
        var row = reports.selectById(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.REPORT_NOT_FOUND);
        }
        return row;
    }

    @Override
    public FileContent image(UUID id, UUID fileId) {
        var ids = get(id).getEvidenceFileIds();
        if (ids == null || !ids.contains(fileId)) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }
        return files.read(fileId);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<MyReport> mine(UUID userId, ReportState status, int page, int size) {
        return list(userId, status, null, null, page, size).map(MyReport::from);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<ContentReport> list(UUID reporter, ReportState status, ReportTarget type, UUID targetId,
                                          int page, int size) {
        var rows = reports.pageReports(new Page<>(page, size), reporter, status, type, targetId);
        return new PagedResult<>(rows.getRecords(), page, size, rows.getTotal());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<ReportGroup> groups(ReportState status, ReportTarget type, int page, int size) {
        var rows = reports.groups(new Page<>(page, size), status, type);
        var latestIds = rows.getRecords().stream().map(ReportGroup.Row::latestReportId).toList();
        Map<UUID, ContentReport> latest = latestIds.isEmpty() ? Map.of()
                : reports.selectByIds(latestIds).stream()
                        .collect(Collectors.toMap(ContentReport::getId, Function.identity()));
        var groups = rows.getRecords().stream()
                .map(row -> row.toView(latest.get(row.latestReportId())))
                .toList();
        return new PagedResult<>(groups, page, size, rows.getTotal());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReportDecisionView visibleDecision(UUID reportId, UUID viewer) {
        var report = get(reportId);
        boolean responsible = report.getStatus() == ReportState.PUNISHED && report.getTargetOwnerId().equals(viewer);
        if (report.getModerationDecisionId() == null || (!report.getReporterId().equals(viewer) && !responsible)) {
            throw new BusinessException(ErrorCode.REPORT_NOT_FOUND);
        }
        return ReportDecisionView.from(report, decision(report.getModerationDecisionId()));
    }

    @Override
    public ModerationDecision decision(UUID id) {
        var row = decisions.selectById(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.REPORT_NOT_FOUND, "治理决定不存在");
        }
        return row;
    }
}
