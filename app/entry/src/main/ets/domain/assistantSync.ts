/**
 * 助手页面与领域/传输层的桥接模块（纯 TS，ArkTS 严格兼容，node --test 可直接运行）。
 *
 * 负责两件事：
 * 1. 从 AssistantResponse（understanding.slots + card）构造 SessionSnapshot，
 *    驱动 DraftStore.restore() 并完整重建 knownKeys / knownValues 与编辑表单项。
 * 2. 封装 SseFrameParser + StreamAssembler 的增量事件消费、卡片/快照落地与序号缺口重连决策。
 *
 * 约束：不用 any / unknown / Record / enum / 判别联合 / 动态属性索引。
 */

import type {
  AssistantResponse,
  CardBlock,
  DraftFieldKey,
  StreamEndReason,
  SummaryRow,
  TaskStatus,
  UiCard,
  ValueSource
} from '../protocol/types.ts';
import { DRAFT_FIELD_DEFS, isKnownDraftField } from '../protocol/whitelist.ts';
import { cardProblems } from '../ui/cardGuard.ts';
import { DraftStore } from './draftModel.ts';
import type { DraftFieldValue, DraftPhase, SessionSnapshot, TaskDraft } from './draftModel.ts';
import { SseFrameParser, StreamAssembler, Utf8ChunkDecoder } from '../transport/sseParser.ts';
import type { SseFrame } from '../transport/sseParser.ts';
import type { StreamEvent } from '../transport/events.ts';

export type SlotScalar = string | number | boolean | number[];

/** 与后端 TaskDraft.slots() 23 个键一一对应，避免动态索引 */
export interface UnderstandingSlotsView {
  goal?: SlotScalar;
  intent?: SlotScalar;
  persona?: SlotScalar;
  title?: SlotScalar;
  category?: SlotScalar;
  campus?: SlotScalar;
  location?: SlotScalar;
  deliveryLocation?: SlotScalar;
  deadline?: SlotScalar;
  timeWindow?: SlotScalar;
  rewardType?: SlotScalar;
  rewardAmount?: SlotScalar;
  currency?: SlotScalar;
  rewardDescription?: SlotScalar;
  completionStandard?: SlotScalar;
  requiresProof?: SlotScalar;
  onlyInAppContact?: SlotScalar;
  allowOfflineContact?: SlotScalar;
  riskLevel?: SlotScalar;
  riskDisclosureConfirmed?: SlotScalar;
  shareDormRoom?: SlotScalar;
  itemCount?: SlotScalar;
  contactPreference?: SlotScalar;
}

export interface UnderstandingView {
  intent?: string;
  confidence?: number;
  slots?: UnderstandingSlotsView;
}

export interface KnownFields {
  keys: string[];
  values: string[];
}

export interface EditFieldEntry {
  key: DraftFieldKey;
  value: string;
  source?: ValueSource;
  essential: boolean;
}

export interface DraftSyncResult {
  store: DraftStore;
  restored: boolean;
  snapshot: SessionSnapshot;
  known: KnownFields;
}

export interface StreamConsumeResult {
  acceptedCount: number;
  duplicateCount: number;
  staleCount: number;
  invalidCount: number;
  gapDetected: boolean;
  expectedSequence: number;
  /** gap 时按 expectedSequence - 1 补拉；非 gap 时等于当前 cursor */
  reconnectAfter: number;
  cursor: number;
  textChanged: boolean;
  assistantText: string;
  latestDeltaText: string;
  toolProgressChanged: boolean;
  toolStatusText: string;
  cardUpdated: boolean;
  latestCard?: UiCard;
  cardRejectedReason: string;
  snapshotApplied: boolean;
  taskId?: number;
  taskStatus?: TaskStatus;
  ended: boolean;
  endReason: string;
  needsFullRefresh: boolean;
}

function pad2(value: number): string {
  return value < 10 ? '0' + String(value) : String(value);
}

function formatSlotScalar(value: SlotScalar | undefined | null): string {
  if (value === undefined || value === null) {
    return '';
  }
  if (typeof value === 'string') {
    return value.trim();
  }
  if (typeof value === 'number') {
    return String(value);
  }
  if (typeof value === 'boolean') {
    return value ? 'true' : 'false';
  }
  if (Array.isArray(value) && value.length >= 5) {
    const second = value.length >= 6 ? value[5] : 0;
    return String(value[0]) + '-' + pad2(value[1]) + '-' + pad2(value[2])
      + 'T' + pad2(value[3]) + ':' + pad2(value[4]) + ':' + pad2(second);
  }
  return '';
}

export function normalizeValueSource(raw: string | undefined): ValueSource {
  if (raw === 'USER' || raw === '用户说的') {
    return 'USER';
  }
  if (raw === 'DEFAULT' || raw === '默认' || raw === '默认值') {
    return 'DEFAULT';
  }
  return 'INFERRED';
}

function fieldKeyFromSummaryLabel(label: string): DraftFieldKey | undefined {
  const trimmed = label.trim();
  for (let i = 0; i < DRAFT_FIELD_DEFS.length; i++) {
    if (DRAFT_FIELD_DEFS[i].label === trimmed) {
      return DRAFT_FIELD_DEFS[i].key;
    }
  }
  if (trimmed === '目标') {
    return 'goal';
  }
  if (trimmed === '取件点') {
    return 'location';
  }
  if (trimmed === '截止') {
    return 'deadline';
  }
  if (trimmed === '报酬') {
    return 'rewardAmount';
  }
  if (trimmed === '联络') {
    return 'onlyInAppContact';
  }
  if (trimmed === '风险') {
    return 'riskLevel';
  }
  return undefined;
}

function normalizeSummaryValue(field: DraftFieldKey, rawValue: string): string {
  const text = rawValue.trim();
  if (text.length === 0) {
    return '';
  }
  if (field === 'rewardType') {
    if (text === '现金') {
      return 'CASH';
    }
    if (text === '积分') {
      return 'POINTS';
    }
    if (text === '免费') {
      return 'FREE';
    }
    if (text === '面议') {
      return 'NEGOTIABLE';
    }
    return text;
  }
  if (field === 'riskLevel') {
    if (text === '低') {
      return 'LOW';
    }
    if (text === '中') {
      return 'MEDIUM';
    }
    if (text === '高') {
      return 'HIGH';
    }
    return text;
  }
  if (field === 'rewardAmount' && text.endsWith(' 元')) {
    return text.slice(0, text.length - 2).trim();
  }
  if (field === 'itemCount' && text.endsWith(' 件')) {
    return text.slice(0, text.length - 2).trim();
  }
  if (
    field === 'requiresProof'
    || field === 'onlyInAppContact'
    || field === 'allowOfflineContact'
    || field === 'riskDisclosureConfirmed'
    || field === 'shareDormRoom'
  ) {
    if (text === '是' || text === '仅站内消息') {
      return 'true';
    }
    if (text === '否') {
      return 'false';
    }
  }
  return text;
}

function upsertDraftField(
  fields: DraftFieldValue[],
  field: DraftFieldKey,
  value: string,
  source: ValueSource,
  overwrite: boolean
): void {
  if (value.length === 0) {
    return;
  }
  for (let i = 0; i < fields.length; i++) {
    if (fields[i].field === field) {
      if (overwrite) {
        fields[i] = { field: field, value: value, source: source };
      }
      return;
    }
  }
  fields.push({ field: field, value: value, source: source });
}

interface SummarySourceHint {
  field: DraftFieldKey;
  source: ValueSource;
}

function findSummarySource(hints: SummarySourceHint[], field: DraftFieldKey): ValueSource | undefined {
  for (let i = 0; i < hints.length; i++) {
    if (hints[i].field === field) {
      return hints[i].source;
    }
  }
  return undefined;
}

function collectSummaryHints(card: UiCard | undefined): SummarySourceHint[] {
  const hints: SummarySourceHint[] = [];
  if (card === undefined || card === null) {
    return hints;
  }
  for (let i = 0; i < card.blocks.length; i++) {
    const block: CardBlock = card.blocks[i];
    if (block.type !== 'Summary' || block.rows === undefined) {
      continue;
    }
    for (let j = 0; j < block.rows.length; j++) {
      const row: SummaryRow = block.rows[j];
      const key = fieldKeyFromSummaryLabel(row.label);
      if (key !== undefined) {
        hints.push({ field: key, source: normalizeValueSource(String(row.source)) });
      }
    }
  }
  return hints;
}

function resolveSlotSource(
  field: DraftFieldKey,
  hints: SummarySourceHint[],
  previousDraft: TaskDraft | undefined
): ValueSource {
  const fromSummary = findSummarySource(hints, field);
  if (fromSummary !== undefined) {
    return fromSummary;
  }
  if (previousDraft !== undefined) {
    for (let i = 0; i < previousDraft.fields.length; i++) {
      if (previousDraft.fields[i].field === field) {
        return previousDraft.fields[i].source;
      }
    }
  }
  if (field === 'goal') {
    return 'USER';
  }
  return 'INFERRED';
}

function addSlotField(
  fields: DraftFieldValue[],
  field: DraftFieldKey,
  raw: SlotScalar | undefined,
  hints: SummarySourceHint[],
  previousDraft: TaskDraft | undefined
): void {
  const value = formatSlotScalar(raw);
  if (value.length === 0) {
    return;
  }
  const source = resolveSlotSource(field, hints, previousDraft);
  upsertDraftField(fields, field, value, source, true);
}

function appendSlotsFields(
  fields: DraftFieldValue[],
  understanding: Object | undefined,
  hints: SummarySourceHint[],
  previousDraft: TaskDraft | undefined
): void {
  if (understanding === undefined || understanding === null) {
    return;
  }
  const view = understanding as UnderstandingView;
  const slots = view.slots;
  if (slots === undefined || slots === null) {
    return;
  }
  addSlotField(fields, 'goal', slots.goal, hints, previousDraft);
  addSlotField(fields, 'intent', slots.intent, hints, previousDraft);
  addSlotField(fields, 'persona', slots.persona, hints, previousDraft);
  addSlotField(fields, 'title', slots.title, hints, previousDraft);
  addSlotField(fields, 'category', slots.category, hints, previousDraft);
  addSlotField(fields, 'campus', slots.campus, hints, previousDraft);
  addSlotField(fields, 'location', slots.location, hints, previousDraft);
  addSlotField(fields, 'deliveryLocation', slots.deliveryLocation, hints, previousDraft);
  addSlotField(fields, 'deadline', slots.deadline, hints, previousDraft);
  addSlotField(fields, 'timeWindow', slots.timeWindow, hints, previousDraft);
  addSlotField(fields, 'rewardType', slots.rewardType, hints, previousDraft);
  addSlotField(fields, 'rewardAmount', slots.rewardAmount, hints, previousDraft);
  addSlotField(fields, 'currency', slots.currency, hints, previousDraft);
  addSlotField(fields, 'rewardDescription', slots.rewardDescription, hints, previousDraft);
  addSlotField(fields, 'completionStandard', slots.completionStandard, hints, previousDraft);
  addSlotField(fields, 'requiresProof', slots.requiresProof, hints, previousDraft);
  addSlotField(fields, 'onlyInAppContact', slots.onlyInAppContact, hints, previousDraft);
  addSlotField(fields, 'allowOfflineContact', slots.allowOfflineContact, hints, previousDraft);
  addSlotField(fields, 'riskLevel', slots.riskLevel, hints, previousDraft);
  addSlotField(fields, 'riskDisclosureConfirmed', slots.riskDisclosureConfirmed, hints, previousDraft);
  addSlotField(fields, 'shareDormRoom', slots.shareDormRoom, hints, previousDraft);
  addSlotField(fields, 'itemCount', slots.itemCount, hints, previousDraft);
  addSlotField(fields, 'contactPreference', slots.contactPreference, hints, previousDraft);
}

function appendCardFallbackFields(fields: DraftFieldValue[], card: UiCard | undefined): void {
  if (card === undefined || card === null) {
    return;
  }
  for (let i = 0; i < card.blocks.length; i++) {
    const block: CardBlock = card.blocks[i];
    if (block.type === 'Field' && block.field !== undefined && isKnownDraftField(block.field)) {
      const value = block.value !== undefined ? block.value.trim() : '';
      if (value.length > 0) {
        upsertDraftField(fields, block.field, value, 'USER', false);
      }
    } else if (block.type === 'Summary' && block.rows !== undefined) {
      for (let j = 0; j < block.rows.length; j++) {
        const row: SummaryRow = block.rows[j];
        const key = fieldKeyFromSummaryLabel(row.label);
        if (key !== undefined) {
          const normalized = normalizeSummaryValue(key, row.value);
          if (normalized.length > 0) {
            upsertDraftField(fields, key, normalized, normalizeValueSource(String(row.source)), false);
          }
        }
      }
    }
  }
}

/**
 * 从 AssistantResponse（understanding.slots + card）构建 SessionSnapshot。
 * understanding.slots 提供机器可读原值（含 ISO deadline 与非必填字段），
 * card 提供字段来源标记与缺省回退。
 */
export function buildSessionSnapshot(
  response: AssistantResponse,
  fallbackVersion?: number,
  previousDraft?: TaskDraft
): SessionSnapshot {
  const card = response.card !== null ? response.card : undefined;
  const hints = collectSummaryHints(card);
  const fields: DraftFieldValue[] = [];

  appendSlotsFields(fields, response.understanding, hints, previousDraft);
  appendCardFallbackFields(fields, card);

  const taskVersion = card !== undefined && card.taskVersion > 0
    ? card.taskVersion
    : (fallbackVersion !== undefined && fallbackVersion > 0 ? fallbackVersion : 1);

  const taskId = response.taskId !== undefined && response.taskId !== null
    ? response.taskId
    : (card !== undefined && card.taskId !== undefined && card.taskId !== null ? card.taskId : undefined);

  const state: DraftPhase = response.state;
  const taskStatus: TaskStatus | undefined = state === 'CREATED' && taskId !== undefined ? 'OPEN' : undefined;

  let cardVersion: number | undefined = undefined;
  let tokenExpiresAt: string | undefined = undefined;
  if (card !== undefined && (state === 'AWAITING_CONFIRMATION' || card.kind === 'confirmation')) {
    cardVersion = card.taskVersion > 0 ? card.taskVersion : taskVersion;
    if (card.token !== undefined && card.token !== null && card.token.expiresAt.length > 0) {
      tokenExpiresAt = card.token.expiresAt;
    }
  }

  return {
    sessionId: response.sessionId,
    state: state,
    taskVersion: taskVersion,
    taskId: taskId,
    taskStatus: taskStatus,
    cardVersion: cardVersion,
    tokenExpiresAt: tokenExpiresAt,
    fields: fields
  };
}

/** 从 DraftStore 当前状态拍一份快照，便于网络失败时回滚本地乐观修改 */
export function snapshotOfDraft(draft: TaskDraft): SessionSnapshot {
  const fields: DraftFieldValue[] = [];
  for (let i = 0; i < draft.fields.length; i++) {
    const item = draft.fields[i];
    fields.push({ field: item.field, value: item.value, source: item.source });
  }
  return {
    sessionId: draft.sessionId,
    state: draft.phase,
    taskVersion: draft.version,
    taskId: draft.taskId,
    taskStatus: draft.taskStatus,
    cardVersion: draft.cardVersion,
    tokenExpiresAt: draft.tokenExpiresAt,
    fields: fields
  };
}

/** 从已有快照重建一个 DraftStore 实例（用于乐观修改失败后回滚） */
export function restoreStoreFromSnapshot(snapshot: SessionSnapshot): DraftStore {
  const store = new DraftStore(snapshot.sessionId);
  store.restore(snapshot);
  return store;
}

/** 将服务端 AssistantResponse 同步进 DraftStore，并统一提取 knownKeys / knownValues */
export function restoreDraftFromResponse(
  existingStore: DraftStore | undefined,
  response: AssistantResponse
): DraftSyncResult {
  const store = existingStore !== undefined && existingStore.draft.sessionId === response.sessionId
    ? existingStore
    : new DraftStore(response.sessionId);
  const snapshot = buildSessionSnapshot(response, store.draft.version, store.draft);
  const restored = store.restore(snapshot);
  const known = extractKnownFields(store.draft);
  return {
    store: store,
    restored: restored,
    snapshot: snapshot,
    known: known
  };
}

/** 统一从 DraftStore.draft.fields 提取平铺 knownKeys / knownValues（供表单回填） */
export function extractKnownFields(draft: TaskDraft): KnownFields {
  const keys: string[] = [];
  const values: string[] = [];
  for (let i = 0; i < draft.fields.length; i++) {
    const item = draft.fields[i];
    if (item.value.length === 0) {
      continue;
    }
    let updated = false;
    for (let j = 0; j < keys.length; j++) {
      if (keys[j] === item.field) {
        values[j] = item.value;
        updated = true;
        break;
      }
    }
    if (!updated) {
      keys.push(item.field);
      values.push(item.value);
    }
  }
  return { keys: keys, values: values };
}

export function lookupKnownValue(known: KnownFields, key: string): string {
  for (let i = 0; i < known.keys.length; i++) {
    if (known.keys[i] === key) {
      return known.values[i];
    }
  }
  return '';
}

/**
 * 构建编辑表单条目：
 * - 完整保留 DraftStore 中所有已知字段（含非必填字段与已有截止时间）；
 * - 缺失的截止时间保持空串，绝不误替换为建议时间。
 */
export function buildEditFieldEntries(
  draft: TaskDraft,
  editFieldKeys: DraftFieldKey[],
  essentialKeys: DraftFieldKey[]
): EditFieldEntry[] {
  const entries: EditFieldEntry[] = [];
  for (let i = 0; i < editFieldKeys.length; i++) {
    const key = editFieldKeys[i];
    let matched: DraftFieldValue | undefined = undefined;
    for (let j = 0; j < draft.fields.length; j++) {
      if (draft.fields[j].field === key) {
        matched = draft.fields[j];
        break;
      }
    }
    let essential = false;
    for (let k = 0; k < essentialKeys.length; k++) {
      if (essentialKeys[k] === key) {
        essential = true;
        break;
      }
    }
    const value = matched !== undefined ? matched.value : '';
    if (value.length === 0 && !essential) {
      continue;
    }
    entries.push({
      key: key,
      value: value,
      source: matched !== undefined ? matched.source : undefined,
      essential: essential
    });
  }
  return entries;
}

function phaseFromCard(card: UiCard, currentPhase: DraftPhase): DraftPhase {
  if (card.kind === 'clarification') {
    return 'CLARIFYING';
  }
  if (card.kind === 'comparison') {
    return 'PROPOSING';
  }
  if (card.kind === 'confirmation') {
    return 'AWAITING_CONFIRMATION';
  }
  if (card.kind === 'progress') {
    if (card.taskId !== undefined && card.taskId !== null) {
      return 'CREATED';
    }
    return currentPhase === 'CANCELLED' ? 'CANCELLED' : currentPhase;
  }
  return currentPhase;
}

function mergeStreamCardIntoDraft(draftStore: DraftStore, card: UiCard): void {
  if (card.taskVersion < draftStore.draft.version) {
    return;
  }
  const fields: DraftFieldValue[] = [];
  for (let i = 0; i < draftStore.draft.fields.length; i++) {
    const item = draftStore.draft.fields[i];
    fields.push({ field: item.field, value: item.value, source: item.source });
  }
  // 只补缺、不覆盖已有的结构化 slots 原值（避免把 ISO deadline 覆盖成展示文案）
  appendCardFallbackFields(fields, card);

  const nextPhase = phaseFromCard(card, draftStore.draft.phase);
  const nextTaskId = card.taskId !== undefined && card.taskId !== null
    ? card.taskId
    : draftStore.draft.taskId;
  const cardVersion = nextPhase === 'AWAITING_CONFIRMATION' ? card.taskVersion : undefined;
  const tokenExpiresAt = nextPhase === 'AWAITING_CONFIRMATION' && card.token !== undefined
    ? card.token.expiresAt
    : undefined;

  draftStore.restore({
    sessionId: draftStore.draft.sessionId,
    state: nextPhase,
    taskVersion: card.taskVersion > 0 ? card.taskVersion : draftStore.draft.version,
    taskId: nextTaskId,
    taskStatus: draftStore.draft.taskStatus,
    cardVersion: cardVersion,
    tokenExpiresAt: tokenExpiresAt,
    fields: fields
  });
}

function formatToolProgress(event: StreamEvent): string {
  const name = event.payload.toolName !== undefined && event.payload.toolName.length > 0
    ? event.payload.toolName
    : '工具';
  const status = event.payload.status;
  let statusLabel = '处理中';
  if (status === 'started') {
    statusLabel = '开始执行';
  } else if (status === 'progress') {
    statusLabel = '执行中';
  } else if (status === 'done') {
    statusLabel = '已完成';
  } else if (status === 'failed') {
    statusLabel = '执行失败';
  }
  let text = name + '：' + statusLabel;
  if (event.payload.progress !== undefined) {
    text = text + ' ' + String(event.payload.progress) + '%';
  }
  if (event.payload.message !== undefined && event.payload.message.length > 0) {
    text = text + ' · ' + event.payload.message;
  }
  return text;
}

/**
 * 增量 SSE 同步器：
 * - 持有单个会话的 Utf8ChunkDecoder、SseFrameParser 与 StreamAssembler；
 * - 维护游标 cursor、助理累积文本、工具进度、最新卡片与流结束状态；
 * - 遇到 gap 时返回 expectedSequence 与 reconnectAfter = expectedSequence - 1，
 *   由调用方断开并按 after=reconnectAfter 重连补拉。
 */
export class AssistantStreamSync {
  private readonly sid: string;
  private assembler: StreamAssembler;
  private frameParser: SseFrameParser = new SseFrameParser();
  private utf8Decoder: Utf8ChunkDecoder = new Utf8ChunkDecoder();
  private ended: boolean = false;
  private endReasonValue: StreamEndReason | '' = '';
  private accumulatedText: string = '';
  private toolStatus: string = '';
  private card: UiCard | undefined = undefined;
  private acceptedKinds: string[] = [];
  private gapEvents: number = 0;

  constructor(sessionId: string, initialCursor?: number) {
    this.sid = sessionId;
    this.assembler = new StreamAssembler(sessionId, initialCursor);
  }

  get sessionId(): string {
    return this.sid;
  }

  get cursor(): number {
    return this.assembler.lastSequence;
  }

  get isEnded(): boolean {
    return this.ended;
  }

  get endReason(): string {
    return this.endReasonValue;
  }

  get assistantText(): string {
    return this.accumulatedText;
  }

  get toolStatusText(): string {
    return this.toolStatus;
  }

  get latestCard(): UiCard | undefined {
    return this.card;
  }

  get gapCount(): number {
    return this.gapEvents;
  }

  get kinds(): string[] {
    return this.acceptedKinds.slice();
  }

  /** 断开重连前清空字节与分帧缓冲，但保留 StreamAssembler 的去重表与已确认游标 */
  prepareForReconnect(): void {
    this.frameParser.reset();
    this.utf8Decoder = new Utf8ChunkDecoder();
  }

  consumeBytes(chunk: Uint8Array, draftStore: DraftStore): StreamConsumeResult {
    const text = this.utf8Decoder.push(chunk);
    return this.consumeText(text, draftStore);
  }

  flush(draftStore: DraftStore): StreamConsumeResult {
    const tail = this.utf8Decoder.flush();
    if (tail.length === 0) {
      return this.emptyResult();
    }
    return this.consumeText(tail, draftStore);
  }

  consumeText(chunk: string, draftStore: DraftStore): StreamConsumeResult {
    const frames = this.frameParser.feed(chunk);
    return this.consumeFrames(frames, draftStore);
  }

  consumeFrames(frames: SseFrame[], draftStore: DraftStore): StreamConsumeResult {
    const result = this.emptyResult();
    for (let i = 0; i < frames.length; i++) {
      const accepted = this.assembler.acceptFrame(frames[i]);
      if (accepted.status === 'gap') {
        this.gapEvents += 1;
        result.gapDetected = true;
        result.expectedSequence = accepted.expectedSequence;
        result.reconnectAfter = accepted.expectedSequence > 0 ? accepted.expectedSequence - 1 : 0;
        result.cursor = this.assembler.lastSequence;
        this.prepareForReconnect();
        break;
      }
      if (accepted.status === 'duplicate') {
        result.duplicateCount += 1;
        continue;
      }
      if (accepted.status === 'stale') {
        result.staleCount += 1;
        continue;
      }
      if (accepted.status !== 'accepted' || accepted.event === undefined) {
        result.invalidCount += 1;
        continue;
      }

      const event: StreamEvent = accepted.event;
      result.acceptedCount += 1;
      this.acceptedKinds.push(event.kind);

      if (event.kind === 'text.delta') {
        const delta = event.payload.text !== undefined ? event.payload.text : '';
        if (delta.length > 0) {
          this.accumulatedText += delta;
          result.textChanged = true;
          result.assistantText = this.accumulatedText;
          result.latestDeltaText = delta;
        }
      } else if (event.kind === 'tool.progress') {
        this.toolStatus = formatToolProgress(event);
        result.toolProgressChanged = true;
        result.toolStatusText = this.toolStatus;
      } else if (event.kind === 'schema.card') {
        if (event.payload.card !== undefined) {
          const problems = cardProblems(event.payload.card);
          if (problems.length > 0) {
            result.cardRejectedReason = problems.join('；');
          } else {
            this.card = event.payload.card;
            result.cardUpdated = true;
            result.latestCard = event.payload.card;
            mergeStreamCardIntoDraft(draftStore, event.payload.card);
          }
        }
      } else if (event.kind === 'task.snapshot') {
        if (
          event.payload.taskId !== undefined
          && event.payload.taskStatus !== undefined
          && event.payload.taskVersion !== undefined
        ) {
          const applied = draftStore.applySnapshot(
            event.payload.taskId,
            event.payload.taskStatus,
            event.payload.taskVersion
          );
          if (applied) {
            result.snapshotApplied = true;
            result.taskId = event.payload.taskId;
            result.taskStatus = event.payload.taskStatus;
          }
        }
      } else if (event.kind === 'stream.end') {
        this.endReasonValue = event.payload.reason !== undefined ? event.payload.reason : 'done';
        result.ended = true;
        result.endReason = this.endReasonValue;
        if (this.endReasonValue === 'cursor_expired') {
          this.ended = false;
          result.needsFullRefresh = true;
          this.assembler.resetCursor(0);
          this.prepareForReconnect();
        } else {
          this.ended = true;
        }
      }
    }
    if (!result.gapDetected) {
      result.cursor = this.assembler.lastSequence;
      result.reconnectAfter = this.assembler.lastSequence;
    }
    result.assistantText = this.accumulatedText;
    result.toolStatusText = this.toolStatus;
    if (!result.ended) {
      result.ended = this.ended;
    }
    result.endReason = this.endReasonValue;
    return result;
  }

  private emptyResult(): StreamConsumeResult {
    return {
      acceptedCount: 0,
      duplicateCount: 0,
      staleCount: 0,
      invalidCount: 0,
      gapDetected: false,
      expectedSequence: this.assembler.lastSequence + 1,
      reconnectAfter: this.assembler.lastSequence,
      cursor: this.assembler.lastSequence,
      textChanged: false,
      assistantText: this.accumulatedText,
      latestDeltaText: '',
      toolProgressChanged: false,
      toolStatusText: this.toolStatus,
      cardUpdated: false,
      latestCard: undefined,
      cardRejectedReason: '',
      snapshotApplied: false,
      taskId: undefined,
      taskStatus: undefined,
      ended: this.ended,
      endReason: this.endReasonValue,
      needsFullRefresh: false
    };
  }
}
