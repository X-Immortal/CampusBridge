package com.campusbridge.core.governance.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.account.service.AccountAdminService;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.common.spi.ReportTargetHandler;
import com.campusbridge.core.credit.service.CreditLedger;
import com.campusbridge.core.file.dto.FileContent;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.governance.dto.CreateReport;
import com.campusbridge.core.governance.dto.MyReport;
import com.campusbridge.core.governance.dto.ReportGroup;
import com.campusbridge.core.governance.entity.ContentReport;
import com.campusbridge.core.governance.entity.ModerationDecision;
import com.campusbridge.core.governance.enums.DecisionAction;
import com.campusbridge.core.governance.enums.ReportState;
import com.campusbridge.core.governance.enums.Severity;
import com.campusbridge.core.governance.mapper.ContentReportMapper;
import com.campusbridge.core.governance.mapper.DecisionMapper;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportDecisionService {
    private final ContentReportMapper reports;
    private final DecisionMapper decisions;
    private final Map<ReportTarget, ReportTargetHandler> handlers;
    private final FileService files;
    private final CreditLedger credit;
    private final AccountAdminService accounts;
    private final ApplicationEventPublisher events;

    public ReportDecisionService(ContentReportMapper reports, DecisionMapper decisions,
                                 List<ReportTargetHandler> handlers, FileService files, CreditLedger credit,
                                 AccountAdminService accounts, ApplicationEventPublisher events) {
        this.reports = reports;
        this.decisions = decisions;
        this.handlers = handlers.stream().collect(Collectors.toUnmodifiableMap(ReportTargetHandler::targetType,
                Function.identity()));
        this.files = files;
        this.credit = credit;
        this.accounts = accounts;
        this.events = events;
    }

    @Transactional
    public MyReport submit(long userId, CreateReport body) {
        var evidence = handler(body.targetType()).snapshot(body.targetId(), userId);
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
    public ModerationDecision dismiss(long reportId, long admin, String decisionNote) {
        String note = decisionNote == null || decisionNote.isBlank() ? "举报未成立" : decisionNote;
        return resolve(reportId, admin, DecisionAction.DISMISSED, null, note, false);
    }

    @Transactional
    public ModerationDecision punish(long reportId, long admin, Severity severity, String decisionNote,
                                     boolean disableAccount) {
        if (disableAccount && severity != Severity.SEVERE) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "仅严重违规可禁用账号");
        }
        return resolve(reportId, admin, DecisionAction.PUNISHED, severity, decisionNote, disableAccount);
    }

    private ModerationDecision resolve(long reportId, long admin, DecisionAction action, Severity severity,
                                       String decisionNote, boolean disableAccount) {
        var report = get(reportId);
        List<Long> pending = reports.lockPending(report.getTargetType(), report.getTargetId());
        if (!pending.contains(reportId)) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "举报已经结案");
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
        decision.setCreditDeducted(punish ? -severity.getCreditEvent().getDelta() : 0);
        decision.setHandledAt(LocalDateTime.now());
        if (punish) {
            handler(report.getTargetType()).punish(report.getTargetId(), admin, decisionNote);
            if (disableAccount) {
                accounts.disable(report.getTargetOwnerId());
            }
        }
        if (decisions.insert(decision) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
        if (punish) {
            int deducted = -credit.apply(report.getTargetOwnerId(), null, severity.getCreditEvent(),
                    decision.getId());
            if (deducted != decision.getCreditDeducted()) {
                decision.setCreditDeducted(deducted);
                if (decisions.updateById(decision) != 1) {
                    throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
                }
            }
        }
        var group = reports.selectByIds(pending);
        int changed = reports.update(Wrappers.<ContentReport>lambdaUpdate().in(ContentReport::getId, pending)
                .eq(ContentReport::getStatus, ReportState.PENDING)
                .set(ContentReport::getStatus, punish ? ReportState.PUNISHED : ReportState.DISMISSED)
                .set(ContentReport::getModerationDecisionId, decision.getId())
                .set(ContentReport::getHandledAt, decision.getHandledAt()));
        if (changed != pending.size()) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
        var notified = new HashSet<Long>();
        for (var row : group) {
            if (row.getReporterId() != admin && notified.add(row.getReporterId())) {
                notify(row.getReporterId(), row.getId(), decision.getDecisionNote());
            }
        }
        if (punish && report.getTargetOwnerId() != admin && notified.add(report.getTargetOwnerId())) {
            notify(report.getTargetOwnerId(), reportId, decision.getDecisionNote());
        }
        return decision;
    }

    private void notify(long receiverId, long reportId, String note) {
        events.publishEvent(new NotificationRequested(receiverId, "REPORT_RESOLVED",
                "举报处置结果", note, RelatedType.REPORT, reportId));
    }

    private ReportTargetHandler handler(ReportTarget type) {
        var result = handlers.get(type);
        if (result == null) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "不支持的举报对象");
        }
        return result;
    }

    public ContentReport get(long id) {
        var row = reports.selectById(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.REPORT_NOT_FOUND);
        }
        return row;
    }

    public FileContent image(long id, long fileId) {
        var ids = get(id).getEvidenceFileIds();
        if (ids == null || !ids.contains(fileId)) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }
        return files.read(fileId);
    }

    public PagedResult<MyReport> mine(long userId, ReportState status, int page, int size) {
        return list(userId, status, null, null, page, size).map(MyReport::from);
    }

    public PagedResult<ContentReport> list(Long reporter, ReportState status, ReportTarget type, Long targetId,
                                          int page, int size) {
        var rows = reports.selectPage(new Page<>(page, size), Wrappers.<ContentReport>lambdaQuery()
                .eq(reporter != null, ContentReport::getReporterId, reporter)
                .eq(status != null, ContentReport::getStatus, status)
                .eq(type != null, ContentReport::getTargetType, type).eq(targetId != null, ContentReport::getTargetId,
                        targetId).orderByDesc(ContentReport::getCreatedAt, ContentReport::getId));
        return new PagedResult<>(rows.getRecords(), page, size, rows.getTotal());
    }

    public PagedResult<ReportGroup> groups(ReportState status, ReportTarget type, int page, int size) {
        var rows = reports.groups(new Page<>(page, size), status, type);
        return new PagedResult<>(rows.getRecords(), page, size, rows.getTotal());
    }

    public ModerationDecision visibleDecision(long reportId, long viewer) {
        var report = get(reportId);
        boolean responsible = report.getStatus() == ReportState.PUNISHED && report.getTargetOwnerId() == viewer;
        if (report.getModerationDecisionId() == null || (report.getReporterId() != viewer && !responsible)) {
            throw new BusinessException(ErrorCode.REPORT_NOT_FOUND);
        }
        return decision(report.getModerationDecisionId());
    }

    public ModerationDecision decision(long id) {
        var row = decisions.selectById(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.REPORT_NOT_FOUND, "治理决定不存在");
        }
        return row;
    }
}
