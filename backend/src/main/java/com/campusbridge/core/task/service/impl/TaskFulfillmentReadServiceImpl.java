package com.campusbridge.core.task.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.account.security.CurrentCaller;
import com.campusbridge.core.common.ApiPaths;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.file.dto.view.FileView;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.task.dto.view.CompletionProofView;
import com.campusbridge.core.task.dto.view.CompletionSubmissionView;
import com.campusbridge.core.task.dto.view.FulfillmentDetailView;
import com.campusbridge.core.task.dto.view.FulfillmentHistoryView;
import com.campusbridge.core.task.dto.view.FulfillmentParticipants;
import com.campusbridge.core.task.dto.view.FulfillmentRecordView;
import com.campusbridge.core.task.dto.view.FulfillmentView;
import com.campusbridge.core.task.dto.view.MyFulfillmentView;
import com.campusbridge.core.task.dto.view.PublicTaskSummary;
import com.campusbridge.core.task.dto.view.TaskDisputeView;
import com.campusbridge.core.task.dto.view.TaskFulfillmentView;
import com.campusbridge.core.task.entity.CompletionProof;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.entity.TaskFulfillment;
import com.campusbridge.core.task.enums.FulfillmentRole;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import com.campusbridge.core.task.mapper.CompletionProofFileMapper;
import com.campusbridge.core.task.mapper.CompletionProofFileMapper.ProofFile;
import com.campusbridge.core.task.mapper.CompletionProofMapper;
import com.campusbridge.core.task.mapper.FulfillmentHistoryMapper;
import com.campusbridge.core.task.mapper.TaskDisputeMapper;
import com.campusbridge.core.task.mapper.TaskFulfillmentMapper;
import com.campusbridge.core.task.mapper.TaskMapper;
import com.campusbridge.core.task.service.TaskFulfillmentReadService;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TaskFulfillmentReadServiceImpl implements TaskFulfillmentReadService {
    private final TaskMapper tasks;
    private final TaskFulfillmentMapper fulfillments;
    private final TaskDisputeMapper disputes;
    private final CompletionProofMapper proofs;
    private final CompletionProofFileMapper proofFiles;
    private final FulfillmentHistoryMapper histories;
    private final FileService files;
    private final ApiPaths apiPaths;

    @Override
    public PagedResult<MyFulfillmentView> mine(long viewer, FulfillmentRole role, FulfillmentStatus status,
                                               PageQuery query) {
        var page = fulfillments.selectMine(new Page<>(query.getPage(), query.getSize()), viewer, role, status);
        var taskIds = page.getRecords().stream().map(TaskFulfillment::getTaskId).distinct().toList();
        if (taskIds.isEmpty()) {
            return new PagedResult<>(List.of(), query.getPage(), query.getSize(), page.getTotal());
        }
        var summaries = tasks.selectByIds(taskIds).stream()
                .collect(Collectors.toMap(Task::getId, PublicTaskSummary::from));
        var items = page.getRecords().stream()
                .map(row -> new MyFulfillmentView(FulfillmentView.from(row), summaries.get(row.getTaskId())))
                .toList();
        return new PagedResult<>(items, query.getPage(), query.getSize(), page.getTotal());
    }

    @Override
    public List<FulfillmentView> readable(long taskId, long viewer) {
        boolean admin = CurrentCaller.isAdmin(viewer);
        var rows = fulfillments.listReadable(taskId, viewer, admin);
        if (rows.isEmpty() && tasks.selectVisibleDetail(taskId, viewer, admin) == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return rows;
    }

    @Override
    public FulfillmentDetailView detail(long fulfillmentId, long viewer) {
        var row = readableFulfillment(fulfillmentId, viewer);
        var task = tasks.selectById(row.getTaskId());
        var dispute = disputes.selectForFulfillment(fulfillmentId);
        boolean canReadRoute = row.getRequesterId() == viewer
                || (row.getProviderId() == viewer && (row.getStatus().isActive() || row.getStatus().isCompleted()))
                || (dispute != null && Long.valueOf(viewer).equals(dispute.getHandlerId())
                        && CurrentCaller.isAdmin(viewer));
        var record = record(row);
        return new FulfillmentDetailView(TaskFulfillmentView.from(row), PublicTaskSummary.from(task),
                canReadRoute ? task.getRouteHint() : null, record.submissions(), record.history(),
                TaskDisputeView.from(dispute));
    }

    @Override
    public FulfillmentRecordView readRecord(long fulfillmentId, long viewer) {
        return record(readableFulfillment(fulfillmentId, viewer));
    }

    private TaskFulfillment readableFulfillment(long fulfillmentId, long viewer) {
        var row = fulfillments.selectReadable(fulfillmentId, viewer, CurrentCaller.isAdmin(viewer));
        if (row == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return row;
    }

    private FulfillmentRecordView record(TaskFulfillment row) {
        var history = histories.selectForFulfillment(row.getId()).stream().map(FulfillmentHistoryView::from).toList();
        var submissions = proofs.selectForFulfillment(row.getId());
        if (submissions.isEmpty()) {
            return new FulfillmentRecordView(history, List.of());
        }
        var links = proofFiles.selectForProofs(submissions.stream().map(CompletionProof::getId).toList());
        var byProof = links.stream().collect(Collectors.groupingBy(ProofFile::proofId));
        var metadata = files.metadataByIds(links.stream().map(ProofFile::fileId).distinct().toList());
        var views = submissions.stream().map(proof -> {
            var images = byProof.getOrDefault(proof.getId(), List.of()).stream()
                    .map(link -> FileView.from(metadata.get(link.fileId()),
                            apiPaths.completionImage(row.getTaskId(), proof.getId(), link.fileId()))).toList();
            return new CompletionSubmissionView(CompletionProofView.from(proof), images);
        }).toList();
        return new FulfillmentRecordView(history, views);
    }

    @Override
    public FulfillmentParticipants participants(long taskId, Long fulfillmentId) {
        return fulfillments.participants(taskId, fulfillmentId);
    }

    @Override
    public List<Long> forReviews(long taskId, long viewer, Long fulfillmentId) {
        boolean admin = CurrentCaller.isAdmin(viewer);
        if (fulfillmentId != null) {
            if (fulfillments.participants(taskId, fulfillmentId) == null) {
                throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
            }
            if (fulfillments.selectReadable(fulfillmentId, viewer, admin) == null) {
                throw new BusinessException(ErrorCode.ACCESS_DENIED);
            }
            return List.of(fulfillmentId);
        }
        var task = tasks.selectById(taskId);
        if (task == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        var rows = fulfillments.listReadable(taskId, viewer, admin);
        if (rows.isEmpty() && task.getRequesterId() != viewer) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return rows.stream().map(FulfillmentView::id).toList();
    }
}
