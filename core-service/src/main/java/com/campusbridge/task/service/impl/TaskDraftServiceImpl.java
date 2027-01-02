package com.campusbridge.task.service.impl;

import com.campusbridge.account.security.VerifiedAccount;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.task.dto.query.TaskRecordQuery;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.task.dto.view.TaskDraftView;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.entity.TaskDraft;
import com.campusbridge.task.mapper.TaskDraftMapper;
import com.campusbridge.task.service.TaskDraftService;
import com.campusbridge.task.service.TaskService;
import com.campusbridge.task.service.TaskWorkflow;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class TaskDraftServiceImpl implements TaskDraftService {
    private final TaskDraftMapper drafts;
    private final TaskService tasks;

    @Override
    @VerifiedAccount
    @Transactional(readOnly = true)
    public List<TaskDraftView> list(UUID requesterId) {
        return drafts.selectOwned(requesterId).stream().map(TaskDraftView::from).toList();
    }

    @Override
    @VerifiedAccount
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<TaskDraftView> page(UUID requesterId, TaskRecordQuery query) {
        var page = drafts.selectOwnedPage(requesterId, query);
        var items = page.getRecords().stream().map(TaskDraftView::from).toList();
        return new PagedResult<>(items, query.getPage(), query.getSize(), page.getTotal());
    }

    @Override
    @VerifiedAccount
    @Transactional(readOnly = true)
    public TaskDraftView get(UUID requesterId, UUID draftId) {
        return TaskDraftView.from(owned(requesterId, draftId, false));
    }

    @Override
    @VerifiedAccount
    public TaskDraftView create(UUID requesterId, SaveTaskDraftRequest request) {
        var draft = new TaskDraft();
        draft.setRequesterId(requesterId);
        apply(draft, request);
        TaskWorkflow.require(drafts.insert(draft) == 1);
        return TaskDraftView.from(draft);
    }

    @Override
    @VerifiedAccount
    public TaskDraftView update(UUID requesterId, UUID draftId, int draftVersion, SaveTaskDraftRequest request) {
        var draft = lockDraft(requesterId, draftId, draftVersion);
        apply(draft, request);
        draft.setDraftVersion(draftVersion + 1);
        TaskWorkflow.require(drafts.updateById(draft) == 1);
        return TaskDraftView.from(draft);
    }

    @Override
    @VerifiedAccount
    public void delete(UUID requesterId, UUID draftId, int draftVersion) {
        lockDraft(requesterId, draftId, draftVersion);
        TaskWorkflow.require(drafts.deleteById(draftId) == 1);
    }

    @Override
    @VerifiedAccount
    public TaskView publish(UUID requesterId, UUID draftId, int draftVersion, CreateTaskRequest request) {
        lockDraft(requesterId, draftId, draftVersion);
        var task = tasks.createTask(requesterId, request);
        TaskWorkflow.require(drafts.deleteById(draftId) == 1);
        return task;
    }

    private TaskDraft lockDraft(UUID requesterId, UUID draftId, int draftVersion) {
        var draft = owned(requesterId, draftId, true);
        if (draft.getDraftVersion() != draftVersion) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "草稿已更新，请核对最新版本后再操作");
        }
        return draft;
    }

    private TaskDraft owned(UUID requesterId, UUID draftId, boolean lock) {
        var draft = drafts.selectOwned(requesterId, draftId, lock);
        if (draft == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return draft;
    }

    private void apply(TaskDraft draft, SaveTaskDraftRequest request) {
        draft.setCategory(request.category());
        draft.setMatchingMode(request.matchingMode() == null && request.category() != null
                ? request.category().getDefaultMatchingMode() : request.matchingMode());
        draft.setTitle(request.title());
        draft.setDescription(request.description());
        draft.setCampus(request.campus());
        draft.setLocation(request.location());
        draft.setDeliveryLocation(request.deliveryLocation());
        draft.setDeadline(request.deadline());
        draft.setDeliveryDeadline(request.deliveryDeadline());
        draft.setRewardType(request.rewardType());
        draft.setRewardAmount(request.rewardAmount());
        draft.setRewardDescription(request.rewardDescription());
        draft.setCompletionStandard(request.completionStandard());
        draft.setRequiresProof(Boolean.TRUE.equals(request.requiresProof()));
        draft.setRouteHint(request.routeHint());
    }
}
