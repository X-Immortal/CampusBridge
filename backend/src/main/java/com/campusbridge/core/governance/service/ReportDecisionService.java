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
import com.campusbridge.core.governance.dto.ResolveReports;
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
        row.setCreatedAt(LocalDateTime.now());
        if (reports.insert(row) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT);
        }
        return MyReport.from(row);
    }

    @Transactional
    public ModerationDecision resolve(long reportId, long admin, ResolveReports body) {
        var report = get(reportId);
        List<Long> pending = reports.lockPending(report.getTargetType(), report.getTargetId());
        if (!pending.contains(reportId)) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "举报已经结案");
        }
        boolean punish = body.action() == DecisionAction.PUNISHED;
        if (punish != (body.severity() != null) || (body.disableAccount() && body.severity() != Severity.SEVERE)) {
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR, "裁决结果、处分等级与禁用选项不匹配");
        }
        if (punish && (body.decisionNote() == null || body.decisionNote().isBlank())) {
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR, "处分须填写处理说明");
        }
        var decision = new ModerationDecision();
        decision.setTargetType(report.getTargetType());
        decision.setTargetId(report.getTargetId());
        decision.setHandlerId(admin);
        decision.setAction(body.action());
        decision.setDecisionNote(body.decisionNote() == null || body.decisionNote().isBlank()
                ? "举报未成立" : body.decisionNote());
        decision.setSeverity(body.severity());
        decision.setTargetUserId(report.getTargetOwnerId());
        decision.setAccountDisabled(punish && (body.disableAccount() || report.getTargetType() == ReportTarget.USER));
        decision.setCreditDeducted(punish ? -body.severity().getCreditEvent().getDelta() : 0);
        decision.setHandledAt(LocalDateTime.now());
        if (punish) {
            handler(report.getTargetType()).punish(report.getTargetId(), admin, body.decisionNote());
            if (body.disableAccount() && report.getTargetType() != ReportTarget.USER) {
                accounts.disable(report.getTargetOwnerId());
            }
        }
        if (decisions.insert(decision) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT);
        }
        if (punish) {
            int deducted = -credit.apply(report.getTargetOwnerId(), null, body.severity().getCreditEvent(),
                    decision.getId());
            if (deducted != decision.getCreditDeducted()) {
                decision.setCreditDeducted(deducted);
                if (decisions.updateById(decision) != 1) {
                    throw new BusinessException(ErrorCode.COMMON_003_CONFLICT);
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
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT);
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
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR, "不支持的举报对象");
        }
        return result;
    }

    public ContentReport get(long id) {
        var row = reports.selectById(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.REPORT_001_NOT_FOUND);
        }
        return row;
    }

    public FileContent image(long id, long fileId) {
        var ids = get(id).getEvidenceFileIds();
        if (ids == null || !ids.contains(fileId)) {
            throw new BusinessException(ErrorCode.FILE_003_NOT_FOUND);
        }
        return files.read(fileId);
    }

    public PagedResult<MyReport> mine(long userId, ReportState status, int page, int size) {
        var result = list(userId, status, null, null, page, size);
        return new PagedResult<>(result.getItems().stream().map(MyReport::from).toList(),
                result.getPage(), result.getSize(), result.getTotal());
    }

    public PagedResult<ContentReport> list(Long reporter, ReportState status, ReportTarget type, Long targetId,
                                          int page, int size) {
        int current = Math.max(1, page);
        int limit = Math.max(1, Math.min(size, 100));
        var rows = reports.selectPage(new Page<>(current, limit), Wrappers.<ContentReport>lambdaQuery()
                .eq(reporter != null, ContentReport::getReporterId, reporter)
                .eq(status != null, ContentReport::getStatus, status)
                .eq(type != null, ContentReport::getTargetType, type).eq(targetId != null, ContentReport::getTargetId,
                        targetId).orderByDesc(ContentReport::getCreatedAt, ContentReport::getId));
        return new PagedResult<>(rows.getRecords(), current, limit, rows.getTotal());
    }

    public PagedResult<ReportGroup> groups(ReportState status, ReportTarget type, int page, int size) {
        int current = Math.max(1, page);
        int limit = Math.max(1, Math.min(size, 100));
        var rows = reports.groups(new Page<>(current, limit), status, type);
        return new PagedResult<>(rows.getRecords(), current, limit, rows.getTotal());
    }

    public ModerationDecision visibleDecision(long reportId, long viewer) {
        var report = get(reportId);
        boolean responsible = report.getStatus() == ReportState.PUNISHED && report.getTargetOwnerId() == viewer;
        if (report.getModerationDecisionId() == null || (report.getReporterId() != viewer && !responsible)) {
            throw new BusinessException(ErrorCode.REPORT_001_NOT_FOUND);
        }
        return decision(report.getModerationDecisionId());
    }

    public ModerationDecision decision(long id) {
        var row = decisions.selectById(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.REPORT_001_NOT_FOUND, "治理决定不存在");
        }
        return row;
    }
}
