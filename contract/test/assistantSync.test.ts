/**
 * 助手冷启动恢复、编辑表单重建与增量 SSE 同步测试（P2-5）。
 * 被测代码：app/entry/src/main/ets/domain/assistantSync.ts（纯 TS，ArkTS 严格兼容）。
 */

import { test } from 'node:test';
import assert from 'node:assert/strict';

import type { AssistantResponse, DraftFieldKey, UiCard } from '../src/protocol/types.ts';
import { makeEvent } from '../src/transport/events.ts';
import { formatSseFrame } from '../src/transport/sse.ts';
import { DraftStore } from '../../app/entry/src/main/ets/domain/draftModel.ts';
import {
  AssistantStreamSync,
  buildEditFieldEntries,
  lookupKnownValue,
  restoreDraftFromResponse,
  restoreStoreFromSnapshot,
  snapshotOfDraft
} from '../../app/entry/src/main/ets/domain/assistantSync.ts';

const EDIT_FIELD_KEYS: DraftFieldKey[] = [
  'deadline',
  'location',
  'deliveryLocation',
  'rewardType',
  'rewardAmount',
  'itemCount',
  'completionStandard',
  'contactPreference',
  'title'
];

const ESSENTIAL_EDIT_KEYS: DraftFieldKey[] = [
  'title',
  'deadline',
  'location',
  'rewardAmount',
  'completionStandard'
];

function confirmationCard(sessionId: string, taskVersion: number, expiresAt: string): UiCard {
  return {
    schemaVersion: '1.0',
    cardId: 'card-confirm-' + String(taskVersion),
    sessionId: sessionId,
    taskVersion: taskVersion,
    kind: 'confirmation',
    title: '确认一下，点“确认发布”才生效',
    blocks: [
      {
        type: 'Summary',
        rows: [
          { label: '标题', value: '今晚代取三个快递', source: 'INFERRED' },
          { label: '取件地点', value: '北门菜鸟驿站', source: 'USER' },
          { label: '送达地点', value: '5 号楼一层货架', source: 'USER' },
          { label: '截止时间', value: '11-27 21:30', source: 'USER' },
          { label: '取件件数', value: '3 件', source: 'USER' },
          { label: '报酬形式', value: '现金', source: 'USER' },
          { label: '报酬数量', value: '8 元', source: 'USER' },
          { label: '完成标准', value: '放货架后拍照发站内信', source: 'USER' }
        ]
      }
    ],
    actions: [
      { actionId: 'confirm', label: '确认发布', kind: 'primary', requiresConfirmation: true },
      { actionId: 'edit', label: '还要改一处', kind: 'secondary', requiresConfirmation: false },
      { actionId: 'cancel', label: '取消', kind: 'secondary', requiresConfirmation: false }
    ],
    paramDigest: 'digest-v' + String(taskVersion),
    token: {
      value: 'tok-' + String(taskVersion),
      expiresAt: expiresAt,
      nonce: 'nonce-' + String(taskVersion),
      paramDigest: 'digest-v' + String(taskVersion)
    },
    generatedBy: 'rule'
  };
}

test('冷启动恢复：DraftStore.restore 生效且 knownKeys/knownValues 与编辑表单完整重建', () => {
  const sessionId = 's-cold-1';
  const expiresAt = '2026-11-27T23:59:00.000Z';
  const response: AssistantResponse = {
    sessionId: sessionId,
    traceId: 'trace-cold-1',
    state: 'AWAITING_CONFIRMATION',
    understanding: {
      intent: 'CREATE_TASK',
      confidence: 0.95,
      slots: {
        goal: '今晚帮我取三个快递送到5号楼一层货架',
        title: '今晚代取三个快递',
        location: '北门菜鸟驿站',
        deliveryLocation: '5 号楼一层货架',
        deadline: '2026-11-27T21:30:00',
        rewardType: 'CASH',
        rewardAmount: 8,
        itemCount: 3,
        completionStandard: '放货架后拍照发站内信',
        contactPreference: 'IN_APP'
      }
    },
    card: confirmationCard(sessionId, 4, expiresAt)
  };

  const synced = restoreDraftFromResponse(undefined, response);
  assert.equal(synced.restored, true);
  assert.equal(synced.store.draft.phase, 'AWAITING_CONFIRMATION');
  assert.equal(synced.store.draft.version, 4);
  assert.equal(synced.store.draft.cardVersion, 4);
  assert.equal(synced.store.draft.tokenExpiresAt, expiresAt);

  // knownKeys / knownValues 保留完整机器原值（含 ISO 截止时间与非必填字段）
  assert.equal(lookupKnownValue(synced.known, 'deadline'), '2026-11-27T21:30:00');
  assert.equal(lookupKnownValue(synced.known, 'deliveryLocation'), '5 号楼一层货架');
  assert.equal(lookupKnownValue(synced.known, 'rewardType'), 'CASH');
  assert.equal(lookupKnownValue(synced.known, 'itemCount'), '3');
  assert.equal(lookupKnownValue(synced.known, 'contactPreference'), 'IN_APP');

  // 编辑表单包含所有已恢复的非必填字段，且已有截止时间不被替换成建议时间
  const entries = buildEditFieldEntries(synced.store.draft, EDIT_FIELD_KEYS, ESSENTIAL_EDIT_KEYS);
  const entryKeys = entries.map((e) => e.key);
  assert.ok(entryKeys.includes('deliveryLocation'));
  assert.ok(entryKeys.includes('rewardType'));
  assert.ok(entryKeys.includes('itemCount'));
  assert.ok(entryKeys.includes('contactPreference'));

  const deadlineEntry = entries.find((e) => e.key === 'deadline');
  assert.ok(deadlineEntry !== undefined);
  assert.equal(deadlineEntry.value, '2026-11-27T21:30:00');

  // 确认预检在未过期时放行，过期时拦截
  assert.equal(synced.store.confirm('tok-4', '2026-11-27T20:00:00.000Z').ok, true);
  assert.equal(synced.store.confirm('tok-4', '2026-11-28T00:00:00.000Z').code, 'K13_TOKEN_EXPIRED');

  // 乐观修改后旧卡失效；若提交失败可通过快照准确回滚
  const beforeEdit = snapshotOfDraft(synced.store.draft);
  synced.store.setUserField('rewardAmount', '10');
  assert.equal(synced.store.draft.phase, 'CLARIFYING');
  assert.equal(synced.store.confirm('tok-4', '2026-11-27T20:00:00.000Z').code, 'K13_WRONG_PHASE');

  const rolledBack = restoreStoreFromSnapshot(beforeEdit);
  assert.equal(rolledBack.draft.phase, 'AWAITING_CONFIRMATION');
  assert.equal(rolledBack.draft.version, 4);
  assert.equal(rolledBack.getField('rewardAmount')?.value, '8');
});

test('冷启动恢复时缺失截止时间保持为空，不误替换为建议时间', () => {
  const sessionId = 's-cold-missing-deadline';
  const response: AssistantResponse = {
    sessionId: sessionId,
    traceId: 'trace-cold-2',
    state: 'CLARIFYING',
    understanding: {
      slots: {
        goal: '帮取快递',
        location: '北门菜鸟驿站',
        itemCount: 2
      }
    },
    card: {
      schemaVersion: '1.0',
      cardId: 'card-clarify-1',
      sessionId: sessionId,
      taskVersion: 2,
      kind: 'clarification',
      title: '先补全这几项',
      blocks: [
        { type: 'Field', field: 'deadline', label: '截止时间', required: true }
      ],
      actions: [
        { actionId: 'answer', label: '补全并继续', kind: 'primary', requiresConfirmation: false }
      ]
    }
  };

  const synced = restoreDraftFromResponse(undefined, response);
  assert.equal(synced.restored, true);
  assert.equal(lookupKnownValue(synced.known, 'deadline'), '');
  assert.equal(lookupKnownValue(synced.known, 'itemCount'), '2');

  const entries = buildEditFieldEntries(synced.store.draft, EDIT_FIELD_KEYS, ESSENTIAL_EDIT_KEYS);
  const deadlineEntry = entries.find((e) => e.key === 'deadline');
  assert.ok(deadlineEntry !== undefined);
  assert.equal(deadlineEntry.value, '');
  assert.ok(entries.some((e) => e.key === 'itemCount' && e.value === '2'));
});

test('增量消费五类流事件并推进 streamCursor，不覆盖结构化 slots', () => {
  const sessionId = 's-stream-1';
  const store = new DraftStore(sessionId);
  store.restore({
    sessionId: sessionId,
    state: 'CLARIFYING',
    taskVersion: 1,
    fields: [
      { field: 'deadline', value: '2026-11-27T21:30:00', source: 'USER' },
      { field: 'contactPreference', value: 'IN_APP', source: 'USER' }
    ]
  });

  const sync = new AssistantStreamSync(sessionId);
  const clarifyCard: UiCard = {
    schemaVersion: '1.0',
    cardId: 'card-1',
    sessionId: sessionId,
    taskVersion: 1,
    kind: 'clarification',
    title: '补全信息',
    blocks: [{ type: 'Field', field: 'location', label: '取件地点', value: '北门', required: true }],
    actions: [{ actionId: 'answer', label: '继续', kind: 'primary', requiresConfirmation: false }]
  };

  // 第一批：按字节喂入 text.delta + schema.card
  const wire1 =
    formatSseFrame(makeEvent(sessionId, 1, 'text.delta', { text: '还差取件地点。' })) +
    formatSseFrame(makeEvent(sessionId, 2, 'schema.card', { card: clarifyCard }));
  const res1 = sync.consumeBytes(new TextEncoder().encode(wire1), store);

  assert.equal(res1.acceptedCount, 2);
  assert.equal(res1.gapDetected, false);
  assert.equal(res1.cursor, 2);
  assert.equal(res1.textChanged, true);
  assert.equal(res1.assistantText, '还差取件地点。');
  assert.equal(res1.cardUpdated, true);
  assert.equal(res1.latestCard?.cardId, 'card-1');

  // 第二批：确认卡 + 工具进度 + 任务快照 + 流结束
  const confirmCard = confirmationCard(sessionId, 3, '2026-11-27T23:59:00.000Z');
  const wire2 =
    formatSseFrame(makeEvent(sessionId, 3, 'text.delta', { text: '方案已锁定。' })) +
    formatSseFrame(makeEvent(sessionId, 4, 'schema.card', { card: confirmCard })) +
    formatSseFrame(makeEvent(sessionId, 5, 'tool.progress', {
      toolName: 'createTask',
      status: 'started',
      progress: 30,
      message: '正在写入任务'
    })) +
    formatSseFrame(makeEvent(sessionId, 6, 'task.snapshot', {
      taskId: 1024,
      taskStatus: 'OPEN',
      taskVersion: 3
    })) +
    formatSseFrame(makeEvent(sessionId, 7, 'tool.progress', {
      toolName: 'createTask',
      status: 'done',
      progress: 100,
      message: '已发布'
    })) +
    formatSseFrame(makeEvent(sessionId, 8, 'stream.end', { reason: 'done', message: '完成' }));

  const res2 = sync.consumeText(wire2, store);
  assert.equal(res2.acceptedCount, 6);
  assert.equal(res2.cursor, 8);
  assert.equal(sync.cursor, 8);
  assert.equal(res2.assistantText, '还差取件地点。方案已锁定。');
  assert.equal(res2.toolProgressChanged, true);
  assert.equal(res2.toolStatusText, 'createTask：已完成 100% · 已发布');
  assert.equal(res2.cardUpdated, true);
  assert.equal(res2.latestCard?.cardId, 'card-confirm-3');
  assert.equal(res2.snapshotApplied, true);
  assert.equal(res2.taskId, 1024);
  assert.equal(res2.taskStatus, 'OPEN');
  assert.equal(res2.ended, true);
  assert.equal(res2.endReason, 'done');

  // DraftStore 同步到 CREATED，且原有 ISO deadline / contactPreference 未被展示文本覆盖
  assert.equal(store.draft.phase, 'CREATED');
  assert.equal(store.draft.taskId, 1024);
  assert.equal(store.draft.taskStatus, 'OPEN');
  assert.equal(store.getField('deadline')?.value, '2026-11-27T21:30:00');
  assert.equal(store.getField('contactPreference')?.value, 'IN_APP');
});

test('流中出现坏卡会被拒绝，保留上一张合法卡片', () => {
  const sessionId = 's-bad-card';
  const store = new DraftStore(sessionId);
  const sync = new AssistantStreamSync(sessionId);

  const validCard = confirmationCard(sessionId, 1, '2026-11-27T23:59:00.000Z');
  const badCard: UiCard = {
    schemaVersion: '1.0',
    cardId: 'card-bad',
    sessionId: sessionId,
    taskVersion: 2,
    kind: 'confirmation',
    title: '缺少确认标记的危险卡',
    blocks: [{ type: 'Text', text: 'bad' }],
    actions: [{ actionId: 'confirm', label: '直接建单', kind: 'primary', requiresConfirmation: false }]
  };

  const wire =
    formatSseFrame(makeEvent(sessionId, 1, 'schema.card', { card: validCard })) +
    formatSseFrame(makeEvent(sessionId, 2, 'schema.card', { card: badCard }));
  const res = sync.consumeText(wire, store);

  assert.equal(res.cursor, 2);
  assert.equal(sync.latestCard?.cardId, validCard.cardId);
  assert.ok(res.cardRejectedReason.includes('副作用动作缺少确认'));
});

test('序号缺口返回 after = expected - 1，重连补拉后状态收敛且不重复应用', () => {
  const sessionId = 's-gap-1';
  const store = new DraftStore(sessionId);
  const sync = new AssistantStreamSync(sessionId);

  const confirmCard = confirmationCard(sessionId, 2, '2026-11-27T23:59:00.000Z');
  const ev1 = makeEvent(sessionId, 1, 'text.delta', { text: '第一步完成。' });
  const ev2 = makeEvent(sessionId, 2, 'tool.progress', {
    toolName: 'createTask',
    status: 'progress',
    progress: 50,
    message: '校验中'
  });
  const ev3 = makeEvent(sessionId, 3, 'schema.card', { card: confirmCard });
  const ev4 = makeEvent(sessionId, 4, 'task.snapshot', {
    taskId: 88,
    taskStatus: 'OPEN',
    taskVersion: 2
  });
  const ev5 = makeEvent(sessionId, 5, 'stream.end', { reason: 'done' });

  // 丢掉序号 2：只收到 1 和 3
  const brokenWire = formatSseFrame(ev1) + formatSseFrame(ev3);
  const gapResult = sync.consumeText(brokenWire, store);

  assert.equal(gapResult.acceptedCount, 1);
  assert.equal(gapResult.gapDetected, true);
  assert.equal(gapResult.expectedSequence, 2);
  assert.equal(gapResult.reconnectAfter, 1);
  assert.equal(gapResult.cursor, 1);
  assert.equal(sync.assistantText, '第一步完成。');
  assert.equal(gapResult.latestCard, undefined);
  assert.equal(sync.gapCount, 1);

  // 按 after = reconnectAfter (1) 重连补拉；即使服务端重发了序号 1 也不得重复追加文本
  const replayWire =
    formatSseFrame(ev1) +
    formatSseFrame(ev2) +
    formatSseFrame(ev3) +
    formatSseFrame(ev4) +
    formatSseFrame(ev5);
  const recovered = sync.consumeText(replayWire, store);

  assert.equal(recovered.gapDetected, false);
  assert.equal(recovered.duplicateCount, 1);
  assert.equal(recovered.acceptedCount, 4);
  assert.equal(recovered.cursor, 5);
  assert.equal(sync.cursor, 5);
  assert.equal(sync.assistantText, '第一步完成。');
  assert.equal(recovered.toolStatusText, 'createTask：执行中 50% · 校验中');
  assert.equal(recovered.latestCard?.cardId, confirmCard.cardId);
  assert.equal(sync.latestCard?.cardId, confirmCard.cardId);
  assert.equal(recovered.snapshotApplied, true);
  assert.equal(store.draft.taskId, 88);
  assert.equal(store.draft.phase, 'CREATED');
  assert.equal(recovered.ended, true);
});

test('收到 cursor_expired 时标记全量刷新并归零游标', () => {
  const sessionId = 's-expired-1';
  const store = new DraftStore(sessionId);
  const sync = new AssistantStreamSync(sessionId);

  const wire =
    formatSseFrame(makeEvent(sessionId, 1, 'text.delta', { text: '旧片段' })) +
    formatSseFrame(makeEvent(sessionId, 2, 'stream.end', { reason: 'cursor_expired' }));
  const res = sync.consumeText(wire, store);

  assert.equal(res.ended, true);
  assert.equal(res.endReason, 'cursor_expired');
  assert.equal(res.needsFullRefresh, true);
  assert.equal(sync.cursor, 0);
  assert.equal(sync.isEnded, false);
});
