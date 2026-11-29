import { http } from '@kit.NetworkKit';
import { router } from '@kit.ArkUI';
import type {
  AnswerInput,
  AssistantResponse,
  CardAction,
  CardBlock,
  ChoiceOption,
  DraftFieldKey,
  SummaryRow,
  UiCard
} from '../protocol/types';
import { emptyCard } from '../renderer/CardRenderer';
import { cardProblems } from '../ui/cardGuard';
import { DRAFT_FIELD_DEFS, draftFieldType, isSideEffectAction } from '../protocol/whitelist';
import { DraftStore } from '../domain/draftModel';
import {
  AssistantStreamSync,
  buildEditFieldEntries,
  extractKnownFields,
  restoreDraftFromResponse,
  restoreStoreFromSnapshot,
  snapshotOfDraft
} from '../domain/assistantSync';
import type { StreamConsumeResult } from '../domain/assistantSync';

const DEFAULT_BASE = 'http://127.0.0.1:8081';
const DEMO_GOAL = '我脚受伤了，今晚需要取三个快递，但不希望把宿舍号直接告诉陌生人';
const DEFAULT_DEMO_USERNAME = 'demo_student';
const DEFAULT_DEMO_PASSWORD = 'password';
const MAX_GAP_RETRIES = 3;

// 冷启动恢复用：只存会话 ID 与登录令牌，不存确认令牌/卡片；页面重进时向服务端要稳定快照。
PersistentStorage.persistProp('assistantSessionId', '');
PersistentStorage.persistProp('authToken', '');

interface StartContext {
  traceId?: string;
}

interface StartBody {
  goal: string;
  context: StartContext;
}

interface LoginBody {
  username: string;
  password: string;
}

interface LoginData {
  userId?: number;
  username?: string;
  role?: string;
  token?: string;
  refreshToken?: string;
}

interface LoginEnvelope {
  code?: string;
  message?: string;
  data?: LoginData;
}

interface HttpHeaders {
  'X-Trace-Id': string;
  'Authorization'?: string;
  'Content-Type'?: string;
  'Accept'?: string;
}

interface AnswersBody {
  answers: AnswerInput[];
}

interface SelectBody {
  optionId: string;
}

interface ConfirmBody {
  token: string;
  idempotencyKey: string;
}

interface CancelBody {
  reason: string;
}

/** 一次 HTTP 调用的结果：状态码 + 原始 body，解析放在调用方，错误码才有机会被读出来 */
interface HttpResult {
  status: number;
  body: string;
}

/** 先用它判断这是 AssistantResponse 还是 AssistantException 的 {code,message} */
interface ResultProbe {
  sessionId?: string;
  code?: string;
  message?: string;
  status?: number;
}

function isDigits(text: string): boolean {
  if (text.length === 0) {
    return false;
  }
  for (let i = 0; i < text.length; i++) {
    const ch = text.charAt(i);
    if (ch < '0' || ch > '9') {
      return false;
    }
  }
  return true;
}

/** 只做形状检查：21:00 / 2026-11-27T21:00 / 2026-11-27 21:00 都放行，真正的解析交给后端 */
function looksLikeDateTime(text: string): boolean {
  const trimmed = text.trim();
  if (trimmed.length < 4 || trimmed.indexOf(':') <= 0) {
    return false;
  }
  let digits = 0;
  for (let i = 0; i < trimmed.length; i++) {
    const ch = trimmed.charAt(i);
    if (ch >= '0' && ch <= '9') {
      digits += 1;
      continue;
    }
    if (ch === ':' || ch === '-' || ch === 'T' || ch === ' ') {
      continue;
    }
    return false;
  }
  return digits >= 3;
}

function fieldLabelOf(key: string): string {
  for (let i = 0; i < DRAFT_FIELD_DEFS.length; i++) {
    if (DRAFT_FIELD_DEFS[i].key === key) {
      return DRAFT_FIELD_DEFS[i].label;
    }
  }
  return key;
}

function choiceValuesOf(key: string): string[] {
  if (key === 'rewardType') {
    return ['CASH', 'POINTS', 'NEGOTIABLE', 'FREE'];
  }
  if (key === 'riskLevel') {
    return ['LOW', 'MEDIUM', 'HIGH'];
  }
  if (key === 'currency') {
    return ['CNY'];
  }
  return [];
}

function choiceLabelsOf(key: string): string[] {
  if (key === 'rewardType') {
    return ['现金', '积分', '面议', '免费'];
  }
  if (key === 'riskLevel') {
    return ['低', '中', '高'];
  }
  if (key === 'currency') {
    return ['人民币'];
  }
  return [];
}

/**
 * 助手真实链路页（交互版）。
 *
 * 与旧版最大的区别：不再点一次按钮就把「追问 → 比较 → 确认 → 建单」自动跑完。
 * 这里把每一步拆成用户动作：
 *   1. 一句话开始  → 只出第一张卡（澄清或比较）；
 *   2. 填完澄清卡点「补全并继续」 → 才请求下一张卡；
 *   3. 比较卡选好方案点「就选这个」 → 才签发确认卡和令牌；
 *   4. 确认卡点「确认发布」 → 才真正建单。
 * 任何时候界面只渲染「当前这一张卡」，历史步骤只留一行状态，不堆卡片。
 */
@Entry
@Component
struct Assistant {
  @State baseUrl: string = DEFAULT_BASE;
  @State goal: string = DEMO_GOAL;
  @State demoUsername: string = DEFAULT_DEMO_USERNAME;
  @State demoPassword: string = DEFAULT_DEMO_PASSWORD;
  /** idle / clarify / compare / confirm / edit / done */
  @State stage: string = 'idle';
  @State busy: boolean = false;
  @State statusText: string = '';
  @State errorText: string = '';
  @StorageLink('assistantSessionId') sessionId: string = '';
  @StorageLink('authToken') authToken: string = '';
  @State sessionState: string = '';
  @State traceId: string = '';
  @State stepIndex: number = -1;
  @State hasCard: boolean = false;
  @State card: UiCard = emptyCard();
  @State warnings: string[] = [];
  @State violations: string[] = [];
  @State notesText: string = '';
  @State assumptionsText: string = '';
  @State showAssumptions: boolean = false;
  @State taskId: number = -1;
  @State streamCursor: number = 0;
  @State streamEnded: boolean = false;
  @State assistantStreamText: string = '';
  @State toolProgressText: string = '';
  @State streamText: string = '';
  @State selectedOptionId: string = '';
  @State idempotencyKey: string = '';

  // 澄清 / 编辑表单。ArkTS 里改「数组项」才会稳定触发刷新，所以按索引存值。
  @State formFields: string[] = [];
  @State formLabels: string[] = [];
  @State formHints: string[] = [];
  /** text / number / datetime / enum / bool */
  @State formKinds: string[] = [];
  @State formRequired: boolean[] = [];
  @State formValues: string[] = [];
  @State formChoices: string[][] = [];
  @State formChoiceLabels: string[][] = [];

  // 领域状态与流同步器（由 assistantSync.ts 与 draftModel.ts 驱动，与单测共用同一实现）
  private draftStore: DraftStore | undefined = undefined;
  private streamSync: AssistantStreamSync | undefined = undefined;
  private streamRequest: http.HttpRequest | undefined = undefined;
  private streamConnectionId: number = 0;
  private streamConnecting: boolean = false;
  private gapRetryCount: number = 0;

  // 从 DraftStore.draft.fields 统一重建的键值镜像，供表单回填
  private knownKeys: string[] = [];
  private knownValues: string[] = [];
  private responseCount: number = 0;
  private restoreTried: boolean = false;
  private scroller: Scroller = new Scroller();
  private stepLabels: string[] = ['补全', '选方案', '确认', '建单'];
  private editFieldKeys: DraftFieldKey[] = [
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
  private essentialEditKeys: DraftFieldKey[] = [
    'title',
    'deadline',
    'location',
    'rewardAmount',
    'completionStandard'
  ];

  // ---- 网络与认证 ----------------------------------------------------------

  /** 去掉末尾斜杠，允许用户手填地址（模拟器走 hdc rport，真机填电脑 IP） */
  private base(): string {
    const trimmed = this.baseUrl.trim();
    if (trimmed.length > 0 && trimmed.charAt(trimmed.length - 1) === '/') {
      return trimmed.substring(0, trimmed.length - 1);
    }
    return trimmed;
  }

  private newTraceId(): string {
    return 'app-' + String(Date.now()) + '-' + String(Math.floor(Math.random() * 1000000));
  }

  /** 同一个会话的所有请求共用一个 trace_id，服务端 /api/events 才能串起来。 */
  private traceHeader(): string {
    if (this.traceId.length === 0) {
      this.traceId = this.newTraceId();
    }
    return this.traceId;
  }

  private buildGetHeaders(): HttpHeaders {
    const trace = this.traceHeader();
    if (this.authToken.trim().length > 0) {
      return {
        'X-Trace-Id': trace,
        'Authorization': 'Bearer ' + this.authToken.trim()
      };
    }
    return { 'X-Trace-Id': trace };
  }

  private buildPostHeaders(): HttpHeaders {
    const trace = this.traceHeader();
    if (this.authToken.trim().length > 0) {
      return {
        'Content-Type': 'application/json',
        'X-Trace-Id': trace,
        'Authorization': 'Bearer ' + this.authToken.trim()
      };
    }
    return {
      'Content-Type': 'application/json',
      'X-Trace-Id': trace
    };
  }

  private buildStreamHeaders(): HttpHeaders {
    const trace = this.traceHeader();
    if (this.authToken.trim().length > 0) {
      return {
        'Accept': 'text/event-stream',
        'X-Trace-Id': trace,
        'Authorization': 'Bearer ' + this.authToken.trim()
      };
    }
    return {
      'Accept': 'text/event-stream',
      'X-Trace-Id': trace
    };
  }

  private handleUnauthorized(): void {
    this.authToken = '';
    this.errorText = '登录凭证已失效（HTTP 401），已清空旧令牌，请重试重新登录';
    this.statusText = '登录失效';
  }

  /** 本地无 authToken 时自动用演示账号调用 /api/v1/auth/login 获取令牌 */
  private async ensureAuthToken(): Promise<boolean> {
    if (this.authToken.trim().length > 0) {
      return true;
    }
    const username = this.demoUsername.trim();
    if (username.length === 0 || this.demoPassword.length === 0) {
      this.errorText = '请先填写演示账号和密码以获取登录令牌';
      return false;
    }
    const body: LoginBody = { username: username, password: this.demoPassword };
    const request = http.createHttp();
    try {
      const response = await request.request(this.base() + '/api/v1/auth/login', {
        method: http.RequestMethod.POST,
        header: {
          'Content-Type': 'application/json',
          'X-Trace-Id': this.traceHeader()
        },
        extraData: JSON.stringify(body),
        expectDataType: http.HttpDataType.STRING,
        connectTimeout: 5000,
        readTimeout: 10000
      });
      const status = Number(response.responseCode);
      const text = String(response.result);
      if (status !== 200) {
        this.errorText = '登录失败（HTTP ' + String(status) + '），请检查演示账号配置';
        return false;
      }
      const envelope = JSON.parse(text) as LoginEnvelope;
      if (
        envelope.code === 'SUCCESS'
        && envelope.data !== undefined
        && envelope.data !== null
        && envelope.data.token !== undefined
        && envelope.data.token.length > 0
      ) {
        this.authToken = envelope.data.token;
        return true;
      }
      const message = envelope.message !== undefined && envelope.message.length > 0
        ? envelope.message : '未返回有效令牌';
      this.errorText = '登录失败：' + message;
      return false;
    } catch (error) {
      this.errorText = '登录请求失败：' + String(error);
      return false;
    } finally {
      request.destroy();
    }
  }

  private ensureDraftStore(sessionId: string): DraftStore {
    if (this.draftStore === undefined || this.draftStore.draft.sessionId !== sessionId) {
      this.draftStore = new DraftStore(sessionId);
    }
    return this.draftStore;
  }

  private syncKnownFromDraft(): void {
    if (this.draftStore === undefined) {
      this.knownKeys = [];
      this.knownValues = [];
      return;
    }
    const known = extractKnownFields(this.draftStore.draft);
    this.knownKeys = known.keys;
    this.knownValues = known.values;
  }

  aboutToAppear(): void {
    // 只恢复一次：从任务页返回助手页时不要覆盖用户当前正在填的卡。
    if (!this.restoreTried && this.sessionId.length > 0) {
      this.restoreTried = true;
      this.restoreSession();
    }
  }

  aboutToDisappear(): void {
    this.stopStream();
  }

  private async getJson(path: string): Promise<HttpResult> {
    const authed = await this.ensureAuthToken();
    if (!authed) {
      return { status: 401, body: '' };
    }
    const request = http.createHttp();
    try {
      const response = await request.request(this.base() + path, {
        method: http.RequestMethod.GET,
        header: this.buildGetHeaders(),
        expectDataType: http.HttpDataType.STRING,
        connectTimeout: 5000,
        readTimeout: 15000
      });
      const status = Number(response.responseCode);
      if (status === 401) {
        this.handleUnauthorized();
      }
      return { status: status, body: String(response.result) };
    } finally {
      request.destroy();
    }
  }

  /** 冷启动：拿上次会话 ID 向服务端要稳定快照，经 DraftStore.restore 重建草稿与已知字段。 */
  private async restoreSession(): Promise<void> {
    this.busy = true;
    this.statusText = '正在恢复上次会话…';
    try {
      const result = await this.getJson(
        '/api/assistant/sessions/' + encodeURIComponent(this.sessionId));
      if (result.status === 200) {
        this.applyResult(result);
        if (this.errorText.length === 0) {
          this.statusText = '已恢复上次会话，可继续';
        }
      } else if (result.status === 401) {
        // 已在 getJson 中清空旧 token 并提示登录失效
      } else if (result.status === 404) {
        this.clearSession();
        this.knownKeys = [];
        this.knownValues = [];
        this.stage = 'idle';
        this.statusText = '上次会话已失效，请重新开始';
      } else {
        this.statusText = '恢复失败（HTTP ' + String(result.status) + '），可重新开始';
      }
    } catch (error) {
      this.statusText = '恢复失败：' + String(error);
    } finally {
      this.busy = false;
    }
  }

  private async postJson(path: string, payload: string): Promise<HttpResult> {
    const authed = await this.ensureAuthToken();
    if (!authed) {
      return { status: 401, body: '' };
    }
    const request = http.createHttp();
    try {
      const response = await request.request(this.base() + path, {
        method: http.RequestMethod.POST,
        header: this.buildPostHeaders(),
        extraData: payload,
        expectDataType: http.HttpDataType.STRING,
        connectTimeout: 10000,
        readTimeout: 60000
      });
      const status = Number(response.responseCode);
      if (status === 401) {
        this.handleUnauthorized();
      }
      return { status: status, body: String(response.result) };
    } finally {
      request.destroy();
    }
  }

  private stopStream(): void {
    this.streamConnectionId += 1;
    this.streamConnecting = false;
    if (this.streamRequest !== undefined) {
      try {
        this.streamRequest.off('dataReceive');
        this.streamRequest.off('dataEnd');
        this.streamRequest.destroy();
      } catch (error) {
        // 销毁阶段忽略底层重复关闭错误
      }
      this.streamRequest = undefined;
    }
  }

  /** 按当前 streamCursor 增量拉取 SSE 流，并在遇到序号缺口时按 expected - 1 重连补拉。 */
  private async loadStream(forceReconnect: boolean = false): Promise<void> {
    if (this.sessionId.length === 0) {
      return;
    }
    if (this.streamSync === undefined || this.streamSync.sessionId !== this.sessionId) {
      this.streamSync = new AssistantStreamSync(this.sessionId, this.streamCursor);
      this.streamEnded = false;
      this.gapRetryCount = 0;
    }
    if (this.streamSync.isEnded && !forceReconnect) {
      return;
    }
    if (this.streamConnecting && !forceReconnect) {
      return;
    }
    if (forceReconnect) {
      this.stopStream();
      this.streamSync.prepareForReconnect();
    }

    this.streamConnecting = true;
    const authed = await this.ensureAuthToken();
    if (!authed) {
      this.streamConnecting = false;
      return;
    }

    const activeSessionId = this.sessionId;
    const sync = this.streamSync;
    const afterCursor = this.streamCursor;
    const url = this.base() + '/api/stream?sessionId='
      + encodeURIComponent(activeSessionId) + '&after=' + String(afterCursor);

    const request = http.createHttp();
    this.streamRequest = request;
    this.streamConnectionId += 1;
    const connId = this.streamConnectionId;

    request.on('dataReceive', (data: ArrayBuffer) => {
      if (connId !== this.streamConnectionId || this.sessionId !== activeSessionId) {
        return;
      }
      const store = this.ensureDraftStore(activeSessionId);
      const consumed = sync.consumeBytes(new Uint8Array(data), store);
      this.applyStreamConsumeResult(consumed, sync);
    });

    request.on('dataEnd', () => {
      if (connId !== this.streamConnectionId || this.sessionId !== activeSessionId) {
        return;
      }
      const store = this.ensureDraftStore(activeSessionId);
      const flushed = sync.flush(store);
      if (flushed.acceptedCount > 0 || flushed.gapDetected || flushed.ended) {
        this.applyStreamConsumeResult(flushed, sync);
      }
      this.streamConnecting = false;
    });

    try {
      const statusCode = await request.requestInStream(url, {
        method: http.RequestMethod.GET,
        header: this.buildStreamHeaders(),
        connectTimeout: 5000,
        readTimeout: 120000
      });
      if (connId !== this.streamConnectionId) {
        return;
      }
      if (statusCode === 401) {
        this.handleUnauthorized();
        this.stopStream();
      } else if (statusCode !== 200) {
        this.streamText = '证据流连接失败（HTTP ' + String(statusCode)
          + '，游标 #' + String(this.streamCursor) + '）';
      }
    } catch (error) {
      if (connId === this.streamConnectionId) {
        this.streamText = '证据流读取中断：' + String(error)
          + '（游标 #' + String(this.streamCursor) + '）';
      }
    } finally {
      if (connId === this.streamConnectionId) {
        this.streamConnecting = false;
        if (this.streamRequest === request) {
          try {
            request.off('dataReceive');
            request.off('dataEnd');
            request.destroy();
          } catch (destroyError) {
            // 忽略重复销毁异常
          }
          this.streamRequest = undefined;
        }
      }
    }
  }

  private applyStreamConsumeResult(result: StreamConsumeResult, sync: AssistantStreamSync): void {
    if (result.acceptedCount > 0 && !result.gapDetected) {
      this.gapRetryCount = 0;
    }
    this.streamCursor = result.cursor;

    if (result.textChanged) {
      this.assistantStreamText = result.assistantText;
    }
    if (result.toolProgressChanged) {
      this.toolProgressText = result.toolStatusText;
      this.statusText = result.toolStatusText;
    }
    if (result.cardRejectedReason.length > 0) {
      this.errorText = '流卡片已拒绝：' + result.cardRejectedReason;
    }
    if (result.cardUpdated && result.latestCard !== undefined) {
      this.applyStreamCard(result.latestCard);
    }
    if (result.snapshotApplied) {
      if (result.taskId !== undefined) {
        this.taskId = result.taskId;
      }
      if (this.draftStore !== undefined) {
        this.sessionState = this.draftStore.draft.phase;
        this.stepIndex = this.stepOfState(this.sessionState);
        if (this.draftStore.draft.phase === 'CREATED') {
          this.stage = 'done';
          const statusLabel = result.taskStatus !== undefined ? String(result.taskStatus) : 'OPEN';
          this.statusText = '任务 #' + String(this.taskId) + ' 已同步（状态 ' + statusLabel + '）';
        }
      }
    }
    if (result.gapDetected) {
      this.handleStreamGap(result.expectedSequence, result.reconnectAfter);
      return;
    }
    if (result.ended) {
      if (result.needsFullRefresh) {
        this.streamCursor = 0;
        this.streamEnded = false;
        this.streamText = '服务端事件游标已过期，正在全量恢复会话…';
        this.stopStream();
        this.restoreSession();
        return;
      }
      this.streamEnded = true;
    }

    const kinds = sync.kinds;
    const tail = this.streamEnded
      ? '已结束（' + (result.endReason.length > 0 ? result.endReason : 'done') + '）'
      : '增量同步中';
    this.streamText = '证据流游标 #' + String(this.streamCursor) + ' · ' + tail
      + (kinds.length > 0 ? ' · ' + String(kinds.length) + ' 条：' + kinds.join(' / ') : '');
  }

  private applyStreamCard(streamCard: UiCard): void {
    this.syncKnownFromDraft();
    // 同一张卡由同步接口和流通道各到一次时，不打断用户当前正在输入的表单
    if (this.hasCard && this.card.cardId === streamCard.cardId) {
      return;
    }
    this.card = streamCard;
    this.hasCard = true;
    this.warnings = streamCard.warnings !== undefined ? streamCard.warnings : [];
    if (this.draftStore !== undefined) {
      this.sessionState = this.draftStore.draft.phase;
      this.stepIndex = this.stepOfState(this.sessionState);
    }
    if (streamCard.kind === 'clarification') {
      this.stage = 'clarify';
      this.buildClarifyForm(streamCard);
    } else if (streamCard.kind === 'comparison') {
      this.stage = 'compare';
      this.selectedOptionId = this.firstOptionId(streamCard);
    } else if (streamCard.kind === 'confirmation') {
      this.stage = 'confirm';
      this.idempotencyKey = '';
    } else {
      this.stage = 'done';
    }
  }

  private handleStreamGap(expectedSequence: number, reconnectAfter: number): void {
    this.stopStream();
    this.gapRetryCount += 1;
    if (this.gapRetryCount > MAX_GAP_RETRIES) {
      this.streamText = '证据流序号缺口（期望 #' + String(expectedSequence)
        + '），已达最大重连次数 ' + String(MAX_GAP_RETRIES);
      return;
    }
    this.streamCursor = reconnectAfter;
    this.streamText = '检测到证据流缺口（期望 #' + String(expectedSequence)
      + '），按 after=' + String(reconnectAfter) + ' 重连补拉（第 '
      + String(this.gapRetryCount) + '/' + String(MAX_GAP_RETRIES) + ' 次）';
    this.loadStream(true);
  }

  // ---- 用户动作 -----------------------------------------------------------

  private async handleStart(): Promise<void> {
    if (this.busy) {
      return;
    }
    const goalText = this.goal.trim();
    if (goalText.length === 0) {
      this.errorText = '先写一句你要办的事';
      return;
    }
    this.busy = true;
    this.clearSession();
    this.knownKeys = [];
    this.knownValues = [];
    this.traceId = this.newTraceId();
    this.statusText = '正在理解这句话…（真模型 reasoning 一般 10–30 秒）';
    const body: StartBody = {
      goal: goalText,
      context: { traceId: this.traceId }
    };
    try {
      const result = await this.postJson('/api/assistant', JSON.stringify(body));
      if (result.status !== 401) {
        this.applyResult(result);
      }
    } catch (error) {
      this.errorText = '连不上后端：' + String(error);
      this.statusText = '';
    } finally {
      this.busy = false;
    }
  }

  private async handleEditSubmit(): Promise<void> {
    if (this.busy) {
      return;
    }
    this.errorText = '';
    const isEditStage = this.stage === 'edit';
    const store = this.ensureDraftStore(this.sessionId);
    const answers: AnswerInput[] = [];
    const submittedValues: string[] = [];

    for (let i = 0; i < this.formFields.length; i++) {
      const key = this.formFields[i] as DraftFieldKey;
      const raw = this.formValues[i].trim();
      if (raw.length === 0) {
        if (this.formRequired[i]) {
          this.errorText = '「' + this.formLabels[i] + '」还没填';
          this.scrollTop();
          return;
        }
        continue;
      }
      const kind = this.formKinds[i];
      if (kind === 'number' && !isDigits(raw)) {
        this.errorText = '「' + this.formLabels[i] + '」要填数字';
        this.scrollTop();
        return;
      }
      if (kind === 'datetime' && !looksLikeDateTime(raw)) {
        this.errorText = '「' + this.formLabels[i] + '」请按 2026-11-27T22:00 或 22:00 填写';
        this.scrollTop();
        return;
      }
      let value: Object = raw;
      let normalizedText = raw;
      if (kind === 'number') {
        value = Number(raw);
        normalizedText = String(value);
      } else if (kind === 'bool') {
        value = raw === 'true';
        normalizedText = raw === 'true' ? 'true' : 'false';
      } else if (kind === 'datetime') {
        normalizedText = raw.replace(' ', 'T');
        value = normalizedText;
      }
      if (isEditStage) {
        const existing = store.getField(key);
        if (existing !== undefined && existing.value === normalizedText) {
          continue;
        }
      }
      answers.push({ field: key, value: value });
      submittedValues.push(normalizedText);
    }
    if (answers.length === 0) {
      this.errorText = isEditStage ? '还没有修改任何内容' : '至少填一项才能继续';
      this.scrollTop();
      return;
    }

    // 提交前先通过 DraftStore 记下用户输入并立即作废旧确认卡（K13）；若请求失败则回滚
    const preSnapshot = snapshotOfDraft(store.draft);
    for (let i = 0; i < answers.length; i++) {
      store.setUserField(answers[i].field, submittedValues[i]);
    }
    this.syncKnownFromDraft();

    this.busy = true;
    this.statusText = '提交中，等后端生成下一张卡…';
    const body: AnswersBody = { answers: answers };
    try {
      const result = await this.postJson(
        '/api/assistant/sessions/' + encodeURIComponent(this.sessionId) + '/answers',
        JSON.stringify(body)
      );
      if (result.status !== 200) {
        this.draftStore = restoreStoreFromSnapshot(preSnapshot);
        this.syncKnownFromDraft();
      }
      if (result.status !== 401) {
        this.applyResult(result);
      }
    } catch (error) {
      this.draftStore = restoreStoreFromSnapshot(preSnapshot);
      this.syncKnownFromDraft();
      this.errorText = '提交失败：' + String(error);
    } finally {
      this.busy = false;
    }
  }

  private async chooseOption(): Promise<void> {
    if (this.busy) {
      return;
    }
    if (this.selectedOptionId.length === 0) {
      this.errorText = '先点一个方案，再按「就选这个」';
      this.scrollTop();
      return;
    }
    this.busy = true;
    this.errorText = '';
    this.statusText = '正在锁定方案并申请确认令牌…';
    const body: SelectBody = { optionId: this.selectedOptionId };
    try {
      const result = await this.postJson(
        '/api/assistant/sessions/' + encodeURIComponent(this.sessionId) + '/select',
        JSON.stringify(body)
      );
      if (result.status !== 401) {
        this.applyResult(result);
      }
    } catch (error) {
      this.errorText = '选择失败：' + String(error);
    } finally {
      this.busy = false;
    }
  }

  private async handleConfirm(): Promise<void> {
    if (this.busy) {
      return;
    }
    const token = this.card.token;
    const tokenValue = token !== undefined ? token.value : '';
    const store = this.ensureDraftStore(this.sessionId);
    const precheck = store.confirm(tokenValue, new Date().toISOString());
    if (!precheck.ok) {
      this.errorText = precheck.message;
      this.scrollTop();
      return;
    }
    if (this.idempotencyKey.length === 0) {
      this.idempotencyKey = 'arkui-' + String(Date.now())
        + '-' + String(Math.floor(Math.random() * 100000));
    }
    this.busy = true;
    this.errorText = '';
    this.statusText = '正在校验令牌并写入业务库…';
    const body: ConfirmBody = { token: tokenValue, idempotencyKey: this.idempotencyKey };
    try {
      const result = await this.postJson(
        '/api/assistant/sessions/' + encodeURIComponent(this.sessionId) + '/confirm',
        JSON.stringify(body)
      );
      if (result.status === 401) {
        return;
      }
      if (result.status === 409) {
        store.markConfirmRejected();
      }
      this.applyResult(result);
      if (result.status === 409) {
        if (this.violations.length > 0) {
          this.errorText = '被规则拦住：' + this.violations.join('；') + '（点「还要改一处」改完再确认）';
        } else if (this.warnings.length > 0) {
          this.errorText = '建单被拒绝：' + this.warnings.join('；') + '（点「还要改一处」改完再确认）';
        } else {
          this.errorText = '确认被拒绝，原因见卡片';
        }
      }
    } catch (error) {
      this.errorText = '确认失败：' + String(error);
    } finally {
      this.busy = false;
    }
  }

  private async handleCancel(): Promise<void> {
    if (this.busy) {
      return;
    }
    this.busy = true;
    this.errorText = '';
    this.statusText = '正在撤销这次会话…';
    const body: CancelBody = { reason: '用户取消' };
    try {
      const result = await this.postJson(
        '/api/assistant/sessions/' + encodeURIComponent(this.sessionId) + '/cancel',
        JSON.stringify(body)
      );
      if (result.status === 401) {
        return;
      }
      if (result.status === 200 && this.draftStore !== undefined) {
        this.draftStore.cancel();
      }
      this.applyResult(result);
    } catch (error) {
      this.errorText = '撤销失败：' + String(error);
    } finally {
      this.busy = false;
    }
  }

  private openTask(): void {
    if (this.taskId < 0) {
      this.statusText = '这次没有建单，没有可打开的任务';
      return;
    }
    router.pushUrl({ url: 'pages/TaskDetail', params: { taskId: this.taskId } });
  }

  private onAction(actionId: string): void {
    if (this.busy) {
      return;
    }
    if (actionId === 'answer') {
      this.handleEditSubmit();
    } else if (actionId === 'select') {
      this.chooseOption();
    } else if (actionId === 'confirm') {
      this.handleConfirm();
    } else if (actionId === 'edit') {
      this.beginEdit();
    } else if (actionId === 'cancel') {
      this.handleCancel();
    } else if (actionId === 'open') {
      this.openTask();
    } else {
      this.errorText = '未知动作：' + actionId;
    }
  }

  // ---- 响应落地 ------------------------------------------------------------

  private applyResult(result: HttpResult): void {
    const text = result.body;
    if (text.length === 0) {
      if (result.status !== 401) {
        this.errorText = '后端返回了空 body（HTTP ' + String(result.status) + '）';
      }
      return;
    }
    let probe: ResultProbe = { message: text };
    try {
      probe = JSON.parse(text) as ResultProbe;
    } catch (error) {
      this.errorText = '后端返回不是 JSON（HTTP ' + String(result.status) + '）：' + text;
      return;
    }
    if (probe.sessionId === undefined) {
      this.errorText = probe.message !== undefined ? probe.message : text;
      this.statusText = 'HTTP ' + String(result.status);
      return;
    }
    const response = JSON.parse(text) as AssistantResponse;
    this.applyResponse(response);
  }

  private applyResponse(response: AssistantResponse): void {
    this.responseCount += 1;
    this.sessionId = response.sessionId;
    this.traceId = response.traceId;
    this.sessionState = response.state;
    this.taskId = response.taskId !== undefined && response.taskId !== null ? response.taskId : -1;
    this.errorText = '';

    // 统一经 DraftStore.restore() 同步快照并完整重建 knownKeys / knownValues
    const synced = restoreDraftFromResponse(this.draftStore, response);
    this.draftStore = synced.store;
    this.knownKeys = synced.known.keys;
    this.knownValues = synced.known.values;
    const restoredGoal = this.draftStore.getField('goal');
    if (restoredGoal !== undefined && restoredGoal.value.length > 0) {
      this.goal = restoredGoal.value;
    }

    const violationLines: string[] = [];
    if (response.violations !== undefined) {
      for (let i = 0; i < response.violations.length; i++) {
        const violation = response.violations[i];
        violationLines.push(violation.ruleId + '：' + violation.message);
      }
    }
    this.violations = violationLines;

    const noteLines: string[] = [];
    if (response.notes !== undefined) {
      for (let i = 0; i < response.notes.length; i++) {
        noteLines.push(response.notes[i]);
      }
    }
    this.notesText = noteLines.join(' · ');

    const assumptionLines: string[] = [];
    if (response.assumptions !== undefined) {
      for (let i = 0; i < response.assumptions.length && i < 2; i++) {
        assumptionLines.push(response.assumptions[i]);
      }
      if (response.assumptions.length > 2) {
        assumptionLines.push('…');
      }
    }
    this.assumptionsText = assumptionLines.join('；');
    // 假设是「第一次理解」的产物，回答之后就可能被覆盖；只在第一张卡上展示，避免和后来的值打架。
    this.showAssumptions = this.responseCount === 1 && this.assumptionsText.length > 0;

    if (response.card === undefined || response.card === null) {
      this.statusText = '后端这次没有生成卡片';
      this.loadStream(false);
      return;
    }
    const problems = cardProblems(response.card);
    if (problems.length > 0) {
      // 坏卡整张拒绝，界面上保留上一张，绝不做「只删掉一个危险按钮」的假安全。
      this.errorText = '坏卡已拒绝：' + problems.join('；');
      return;
    }

    this.card = response.card;
    this.hasCard = true;
    this.warnings = response.card.warnings !== undefined ? response.card.warnings : [];
    this.stepIndex = this.stepOfState(response.state);
    this.idempotencyKey = '';
    this.selectedOptionId = '';
    this.formFields = [];
    this.formLabels = [];
    this.formHints = [];
    this.formKinds = [];
    this.formRequired = [];
    this.formValues = [];
    this.formChoices = [];
    this.formChoiceLabels = [];

    const kind = response.card.kind;
    if (kind === 'clarification') {
      this.stage = 'clarify';
      this.buildClarifyForm(response.card);
      this.statusText = '还差 ' + String(this.formFields.length) + ' 项。填完点「补全并继续」才会出下一张卡';
    } else if (kind === 'comparison') {
      this.stage = 'compare';
      this.selectedOptionId = this.firstOptionId(response.card);
      this.statusText = '方案定了就点「就选这个」，确认卡才会出现';
    } else if (kind === 'confirmation') {
      this.stage = 'confirm';
      this.statusText = '逐项核对；点「确认发布」才会真的建单';
    } else {
      this.stage = 'done';
      if (this.taskId >= 0) {
        this.statusText = '任务 #' + String(this.taskId) + ' 已创建，可回任务页看到它';
      } else {
        this.statusText = '会话结束，没有产生业务事实';
      }
    }
    // 每个阶段都按当前 streamCursor 增量拉取/保持 SSE 流同步
    this.loadStream(false);
    this.scrollTop();
  }

  private stepOfState(state: string): number {
    if (state === 'CLARIFYING') {
      return 0;
    }
    if (state === 'PROPOSING') {
      return 1;
    }
    if (state === 'AWAITING_CONFIRMATION') {
      return 2;
    }
    if (state === 'CREATED') {
      return 3;
    }
    return -1;
  }

  // ---- 表单构建 ------------------------------------------------------------

  private buildClarifyForm(card: UiCard): void {
    const fields: string[] = [];
    const labels: string[] = [];
    const hints: string[] = [];
    const kinds: string[] = [];
    const required: boolean[] = [];
    const values: string[] = [];
    const choices: string[][] = [];
    const choiceLabels: string[][] = [];
    for (let i = 0; i < card.blocks.length; i++) {
      const block = card.blocks[i];
      if (block.type !== 'Field' || block.field === undefined) {
        continue;
      }
      const key = String(block.field);
      const type = draftFieldType(key);
      let kind = 'text';
      let options: string[] = [];
      let optionLabels: string[] = [];
      if (type === 'BOOLEAN') {
        kind = 'bool';
        options = ['true', 'false'];
        optionLabels = ['是', '否'];
      } else if (type === 'ENUM') {
        const enumValues = choiceValuesOf(key);
        if (enumValues.length > 0) {
          kind = 'enum';
          options = enumValues;
          optionLabels = choiceLabelsOf(key);
        }
      } else if (type === 'DATETIME') {
        kind = 'datetime';
      } else if (type === 'NUMBER') {
        kind = 'number';
      }
      const initial = this.recall(key);
      fields.push(key);
      labels.push(block.label !== undefined && block.label.length > 0
        ? block.label : fieldLabelOf(key));
      hints.push(block.hint !== undefined ? block.hint : '');
      kinds.push(kind);
      required.push(block.required === true);
      values.push(initial);
      choices.push(options);
      choiceLabels.push(optionLabels);
    }
    this.formFields = fields;
    this.formLabels = labels;
    this.formHints = hints;
    this.formKinds = kinds;
    this.formRequired = required;
    this.formValues = values;
    this.formChoices = choices;
    this.formChoiceLabels = choiceLabels;
  }

  /** 确认卡上的「还要改一处」：按 DraftStore 已恢复/已知字段完整重建编辑表单，不伪造建议时间 */
  private buildEditForm(): void {
    const fields: string[] = [];
    const labels: string[] = [];
    const hints: string[] = [];
    const kinds: string[] = [];
    const required: boolean[] = [];
    const values: string[] = [];
    const choices: string[][] = [];
    const choiceLabels: string[][] = [];
    const store = this.ensureDraftStore(this.sessionId);
    const entries = buildEditFieldEntries(store.draft, this.editFieldKeys, this.essentialEditKeys);

    for (let i = 0; i < entries.length; i++) {
      const entry = entries[i];
      const key = String(entry.key);
      const type = draftFieldType(key);
      let kind = 'text';
      let options: string[] = [];
      let optionLabels: string[] = [];
      if (type === 'BOOLEAN') {
        kind = 'bool';
        options = ['true', 'false'];
        optionLabels = ['是', '否'];
      } else if (type === 'ENUM') {
        const enumValues = choiceValuesOf(key);
        if (enumValues.length > 0) {
          kind = 'enum';
          options = enumValues;
          optionLabels = choiceLabelsOf(key);
        }
      } else if (type === 'DATETIME') {
        kind = 'datetime';
      } else if (type === 'NUMBER') {
        kind = 'number';
      }
      fields.push(key);
      labels.push(fieldLabelOf(key));
      hints.push('');
      kinds.push(kind);
      required.push(false);
      values.push(entry.value);
      choices.push(options);
      choiceLabels.push(optionLabels);
    }
    this.formFields = fields;
    this.formLabels = labels;
    this.formHints = hints;
    this.formKinds = kinds;
    this.formRequired = required;
    this.formValues = values;
    this.formChoices = choices;
    this.formChoiceLabels = choiceLabels;
  }

  private beginEdit(): void {
    this.buildEditForm();
    this.stage = 'edit';
    this.errorText = '';
    this.statusText = '改完点「保存修改」，会重新出比较卡，再确认一次才建单';
  }

  private cancelEdit(): void {
    this.formFields = [];
    this.formLabels = [];
    this.formHints = [];
    this.formKinds = [];
    this.formRequired = [];
    this.formValues = [];
    this.formChoices = [];
    this.formChoiceLabels = [];
    this.stage = 'confirm';
    this.statusText = '已返回确认卡，什么都没改';
  }

  // ---- 表单小工具 ----------------------------------------------------------

  private formIndex(key: string): number {
    for (let i = 0; i < this.formFields.length; i++) {
      if (this.formFields[i] === key) {
        return i;
      }
    }
    return -1;
  }

  private formValueOf(key: string): string {
    const index = this.formIndex(key);
    return index >= 0 ? this.formValues[index] : '';
  }

  private formKindOf(key: string): string {
    const index = this.formIndex(key);
    return index >= 0 ? this.formKinds[index] : 'text';
  }

  private formLabelOf(key: string): string {
    const index = this.formIndex(key);
    return index >= 0 ? this.formLabels[index] : fieldLabelOf(key);
  }

  private formHintOf(key: string): string {
    const index = this.formIndex(key);
    return index >= 0 ? this.formHints[index] : '';
  }

  private formRequiredOf(key: string): boolean {
    const index = this.formIndex(key);
    return index >= 0 ? this.formRequired[index] : false;
  }

  private formChoicesOf(key: string): string[] {
    const index = this.formIndex(key);
    return index >= 0 ? this.formChoices[index] : [];
  }

  private formChoiceLabelAt(key: string, optionIndex: number): string {
    const index = this.formIndex(key);
    if (index < 0) {
      return '';
    }
    const labels = this.formChoiceLabels[index];
    return optionIndex >= 0 && optionIndex < labels.length ? labels[optionIndex] : '';
  }

  private formPlaceholderOf(key: string): string {
    if (key === 'deadline') {
      return '例如 2026-11-27T22:00 或 22:00';
    }
    if (key === 'location') {
      return '例如：北门菜鸟驿站';
    }
    if (key === 'deliveryLocation') {
      return '例如：5 号楼一层货架';
    }
    if (key === 'rewardAmount') {
      return '例如：8';
    }
    if (key === 'itemCount') {
      return '例如：3';
    }
    if (key === 'completionStandard') {
      return '怎样才算完成？写具体一点';
    }
    if (key === 'title') {
      return '用一句话概括这个任务';
    }
    return '在这里填写';
  }

  private setFormValue(key: string, value: string): void {
    const index = this.formIndex(key);
    if (index >= 0) {
      this.formValues[index] = value;
    }
  }

  private recall(key: string): string {
    for (let i = 0; i < this.knownKeys.length; i++) {
      if (this.knownKeys[i] === key) {
        return this.knownValues[i];
      }
    }
    return '';
  }

  private firstOptionId(card: UiCard): string {
    for (let i = 0; i < card.blocks.length; i++) {
      const block = card.blocks[i];
      if (block.type === 'Choice' && block.options !== undefined && block.options.length > 0) {
        if (block.selectedId !== undefined) {
          return block.selectedId;
        }
        return block.options[0].id;
      }
    }
    return '';
  }

  private kindLabel(): string {
    const kind = this.card.kind;
    if (kind === 'clarification') {
      return '澄清';
    }
    if (kind === 'comparison') {
      return '比较';
    }
    if (kind === 'confirmation') {
      return '确认';
    }
    return '进度';
  }

  private sourceLabel(source: string): string {
    if (source === 'INFERRED') {
      return '系统推测';
    }
    if (source === 'DEFAULT') {
      return '默认';
    }
    return '用户说的';
  }

  private progressColor(state: string): string {
    if (state === 'done') {
      return '#2F9E44';
    }
    if (state === 'active') {
      return '#2F6FDE';
    }
    if (state === 'failed') {
      return '#D9480F';
    }
    return '#C7CED8';
  }

  private clearSession(): void {
    this.stopStream();
    this.draftStore = undefined;
    this.streamSync = undefined;
    this.streamCursor = 0;
    this.streamEnded = false;
    this.assistantStreamText = '';
    this.toolProgressText = '';
    this.gapRetryCount = 0;
    this.responseCount = 0;
    this.hasCard = false;
    this.showAssumptions = false;
    this.card = emptyCard();
    this.warnings = [];
    this.violations = [];
    this.notesText = '';
    this.assumptionsText = '';
    this.traceId = '';
    this.sessionId = '';
    this.sessionState = '';
    this.stepIndex = -1;
    this.taskId = -1;
    this.streamText = '';
    this.selectedOptionId = '';
    this.idempotencyKey = '';
    this.errorText = '';
    this.formFields = [];
    this.formLabels = [];
    this.formHints = [];
    this.formKinds = [];
    this.formRequired = [];
    this.formValues = [];
    this.formChoices = [];
    this.formChoiceLabels = [];
  }

  private resetToIdle(): void {
    this.clearSession();
    this.knownKeys = [];
    this.knownValues = [];
    this.stage = 'idle';
    this.statusText = '';
  }

  /** 换了一张卡就回到顶部：否则用户停在上一次的滚动位置，会以为「点了没反应」 */
  private scrollTop(): void {
    this.scroller.scrollEdge(Edge.Top);
  }

  // ---- 界面 ---------------------------------------------------------------

  @Builder
  header() {
    Row() {
      Button('‹ 返回')
        .fontSize(13)
        .height(32)
        .backgroundColor('#FFFFFF')
        .fontColor('#34495E')
        .borderRadius(16)
        .onClick(() => {
          router.back();
        })
      Column() {
        Text('助手 · 真实链路')
          .fontSize(18)
          .fontWeight(FontWeight.Bold)
          .fontColor('#101A2B')
        Text('一次只出一张卡，你点了才往下走')
          .fontSize(11)
          .fontColor('#7A8BA6')
          .margin({ top: 2 })
      }
      .alignItems(HorizontalAlign.Start)
      .layoutWeight(1)
      .margin({ left: 10 })
    }
    .width('100%')
    .padding({ left: 16, right: 16, top: 12, bottom: 8 })
  }

  @Builder
  stepper() {
    Row() {
      ForEach(this.stepLabels, (label: string, index: number) => {
        Row() {
          Text(this.stepIndex > index ? '✓' : String(index + 1))
            .fontSize(11)
            .fontColor(this.stepIndex >= index ? '#FFFFFF' : '#7A8BA6')
            .backgroundColor(this.stepIndex >= index ? '#2F6FDE' : '#E3E8F0')
            .width(20)
            .height(20)
            .textAlign(TextAlign.Center)
            .borderRadius(10)
          Text(label)
            .fontSize(11)
            .fontColor(this.stepIndex === index ? '#2F6FDE' : '#8A9BB3')
            .margin({ left: 4 })
        }
        .margin({ right: 8 })
      }, (label: string, index: number) => label + String(index))
    }
    .width('100%')
    .margin({ top: 2, bottom: 10 })
  }

  @Builder
  goalEditor() {
    Column() {
      Row() {
        Text('一句话需求')
          .fontSize(12)
          .fontColor('#7A8BA6')
          .layoutWeight(1)
      }
      .width('100%')

      TextArea({ text: this.goal })
        .fontSize(14)
        .height(84)
        .margin({ top: 6 })
        .onChange((value: string) => {
          this.goal = value;
        })

      Row() {
        Text('后端')
          .fontSize(11)
          .fontColor('#7A8BA6')
          .width(32)
        TextInput({ text: this.baseUrl })
          .fontSize(12)
          .height(36)
          .layoutWeight(1)
          .margin({ left: 4 })
          .onChange((value: string) => {
            this.baseUrl = value;
          })
      }
      .width('100%')
      .margin({ top: 8 })

      Row() {
        Text('账号')
          .fontSize(11)
          .fontColor('#7A8BA6')
          .width(32)
        TextInput({ text: this.demoUsername, placeholder: '演示账号' })
          .fontSize(12)
          .height(34)
          .layoutWeight(1)
          .margin({ left: 4 })
          .onChange((value: string) => {
            this.demoUsername = value;
          })
        TextInput({ text: this.demoPassword, placeholder: '密码' })
          .fontSize(12)
          .height(34)
          .layoutWeight(1)
          .margin({ left: 6 })
          .type(InputType.Password)
          .onChange((value: string) => {
            this.demoPassword = value;
          })
      }
      .width('100%')
      .margin({ top: 6 })

      Button(this.busy ? '正在理解…' : '一句话开始')
        .width('100%')
        .height(44)
        .margin({ top: 12 })
        .backgroundColor(this.busy ? '#9AB2DE' : '#2F6FDE')
        .fontColor('#FFFFFF')
        .borderRadius(22)
        .enabled(!this.busy)
        .onClick(() => {
          this.handleStart();
        })

      Text('点一次只走到第一张卡：信息不全先追问，信息够才给方案。')
        .fontSize(11)
        .fontColor('#A6B4C8')
        .width('100%')
        .margin({ top: 8 })
    }
    .padding(14)
    .backgroundColor('#FFFFFF')
    .borderRadius(14)
    .width('100%')
  }

  @Builder
  goalSummary() {
    Column() {
      Row() {
        Text('你的需求')
          .fontSize(11)
          .fontColor('#7A8BA6')
          .layoutWeight(1)
        Text(this.sessionId.length > 0 ? '会话 ' + this.sessionId : '新建会话')
          .fontSize(10)
          .fontColor('#A6B4C8')
      }
      .width('100%')

      Text(this.goal)
        .fontSize(13)
        .fontColor('#34495E')
        .width('100%')
        .maxLines(3)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
        .margin({ top: 4 })

      Row() {
        Text(this.sessionState.length > 0 ? '状态 ' + this.sessionState : '')
          .fontSize(10)
          .fontColor('#A6B4C8')
          .layoutWeight(1)
        Button('重新开始')
          .fontSize(11)
          .height(28)
          .backgroundColor('#EEF1F6')
          .fontColor('#34495E')
          .borderRadius(14)
          .enabled(!this.busy)
          .onClick(() => {
            this.resetToIdle();
          })
      }
      .width('100%')
      .margin({ top: 8 })
    }
    .padding(12)
    .backgroundColor('#FFFFFF')
    .borderRadius(12)
    .width('100%')
  }

  @Builder
  statusArea() {
    Column() {
      if (this.busy) {
        Row() {
          LoadingProgress()
            .width(16)
            .height(16)
            .color('#2F6FDE')
          Text('处理中…按钮先禁用，避免重复提交')
            .fontSize(11)
            .fontColor('#2F6FDE')
            .margin({ left: 6 })
        }
        .width('100%')
        .margin({ top: 8 })
      }
      if (this.statusText.length > 0) {
        Text(this.statusText)
          .fontSize(12)
          .fontColor('#34495E')
          .width('100%')
          .margin({ top: 8 })
      }
      if (this.errorText.length > 0) {
        Text('⚠ ' + this.errorText)
          .fontSize(12)
          .fontColor('#D9480F')
          .width('100%')
          .margin({ top: 6 })
          .padding(10)
          .backgroundColor('#FFF0EB')
          .borderRadius(8)
      }
    }
    .width('100%')
  }

  @Builder
  formFieldView(key: string) {
    Column() {
      Row() {
        Text(this.formLabelOf(key))
          .fontSize(13)
          .fontColor('#1F2D3D')
          .layoutWeight(1)
        if (this.formRequiredOf(key)) {
          Text('必填')
            .fontSize(10)
            .fontColor('#D9480F')
        }
      }
      .width('100%')

      if (this.formHintOf(key).length > 0) {
        Text(this.formHintOf(key))
          .fontSize(10)
          .fontColor('#8A9BB3')
          .width('100%')
          .margin({ top: 2 })
      }

      if (this.formKindOf(key) === 'enum' || this.formKindOf(key) === 'bool') {
        Flex({ wrap: FlexWrap.Wrap, justifyContent: FlexAlign.Start }) {
          ForEach(this.formChoicesOf(key), (option: string, optionIndex: number) => {
            Text(this.formChoiceLabelAt(key, optionIndex))
              .fontSize(12)
              .fontColor(this.formValueOf(key) === option ? '#FFFFFF' : '#34495E')
              .backgroundColor(this.formValueOf(key) === option ? '#2F6FDE' : '#EEF1F6')
              .borderRadius(14)
              .padding({ left: 12, right: 12, top: 6, bottom: 6 })
              .margin({ right: 8, top: 8 })
              .onClick(() => {
                if (!this.busy) {
                  this.setFormValue(key, option);
                  this.errorText = '';
                }
              })
          }, (option: string, optionIndex: number) => key + '_' + option + String(optionIndex))
        }
        .width('100%')
      } else {
        TextInput({ text: this.formValueOf(key), placeholder: this.formPlaceholderOf(key) })
          .fontSize(13)
          .height(40)
          .margin({ top: 8 })
          .type(this.formKindOf(key) === 'number' ? InputType.Number : InputType.Normal)
          .onChange((value: string) => {
            this.setFormValue(key, value);
          })
      }
    }
    .alignItems(HorizontalAlign.Start)
    .width('100%')
    .margin({ top: 10 })
    .padding(10)
    .backgroundColor('#F7F9FC')
    .borderRadius(10)
  }

  @Builder
  choiceView(block: CardBlock) {
    Column() {
      ForEach(block.options !== undefined ? block.options : [], (option: ChoiceOption) => {
        Row() {
          Text(this.selectedOptionId === option.id ? '●' : '○')
            .fontSize(15)
            .fontColor(this.selectedOptionId === option.id ? '#2F6FDE' : '#C7CED8')
            .width(22)
          Column() {
            Text(option.label)
              .fontSize(14)
              .fontColor('#1F2D3D')
            if (option.detail !== undefined) {
              Text(option.detail)
                .fontSize(11)
                .fontColor('#7A8BA6')
                .margin({ top: 2 })
            }
          }
          .alignItems(HorizontalAlign.Start)
          .layoutWeight(1)
        }
        .width('100%')
        .padding(10)
        .margin({ top: 8 })
        .borderRadius(10)
        .backgroundColor(this.selectedOptionId === option.id ? '#EAF1FE' : '#F7F9FC')
        .borderWidth(this.selectedOptionId === option.id ? 1 : 0)
        .borderColor('#2F6FDE')
        .onClick(() => {
          if (!this.busy) {
            this.selectedOptionId = option.id;
            this.errorText = '';
          }
        })
      }, (option: ChoiceOption) => this.card.cardId + '_' + option.id)
    }
    .width('100%')
    .margin({ top: 4 })
  }

  @Builder
  summaryView(block: CardBlock) {
    Column() {
      ForEach(block.rows !== undefined ? block.rows : [], (row: SummaryRow, rowIndex: number) => {
        Row() {
          Text(row.label)
            .fontSize(12)
            .fontColor('#7A8BA6')
            .width(84)
          Text(row.value)
            .fontSize(13)
            .fontColor('#1F2D3D')
            .layoutWeight(1)
          Text(this.sourceLabel(row.source))
            .fontSize(10)
            .fontColor(row.source === 'USER' ? '#2F9E44' : '#B08900')
        }
        .width('100%')
        .margin({ top: 6 })
      }, (row: SummaryRow, rowIndex: number) => row.label + '|' + row.value + String(rowIndex))
    }
    .width('100%')
    .margin({ top: 6 })
  }

  @Builder
  blockView(block: CardBlock) {
    if (block.type === 'Text') {
      Text(block.text !== undefined ? block.text : '')
        .fontSize(13)
        .fontColor('#2C3E50')
        .width('100%')
        .margin({ top: 10 })
    } else if (block.type === 'Field') {
      if (this.stage === 'clarify' && block.field !== undefined) {
        this.formFieldView(String(block.field))
      } else {
        Row() {
          Text(block.label !== undefined ? block.label : '')
            .fontSize(13)
            .fontColor('#7A8BA6')
            .width(96)
          Text(block.value !== undefined && block.value.length > 0 ? block.value : '—')
            .fontSize(14)
            .fontColor('#1F2D3D')
            .layoutWeight(1)
        }
        .width('100%')
        .margin({ top: 8 })
      }
    } else if (block.type === 'Choice') {
      this.choiceView(block)
    } else if (block.type === 'Summary') {
      this.summaryView(block)
    } else {
      Row() {
        Circle({ width: 8, height: 8 })
          .fill(this.progressColor(block.state !== undefined ? block.state : 'pending'))
        Text(block.step !== undefined ? block.step : '')
          .fontSize(13)
          .fontColor('#1F2D3D')
          .margin({ left: 8 })
        Text(block.detail !== undefined ? block.detail : '')
          .fontSize(12)
          .fontColor('#7A8BA6')
          .margin({ left: 8 })
          .layoutWeight(1)
      }
      .width('100%')
      .margin({ top: 8 })
    }
  }

  @Builder
  actionRow() {
    if (this.card.actions.length > 0) {
      Flex({ wrap: FlexWrap.Wrap, justifyContent: FlexAlign.End }) {
        ForEach(this.card.actions, (action: CardAction) => {
          Button(action.label)
            .fontSize(13)
            .height(38)
            .backgroundColor(action.kind === 'primary'
              ? (isSideEffectAction(action.actionId) ? '#D9480F' : '#2F6FDE')
              : '#EEF1F6')
            .fontColor(action.kind === 'primary' ? '#FFFFFF' : '#34495E')
            .borderRadius(19)
            .margin({ left: 8, top: 8 })
            .enabled(!this.busy)
            .onClick(() => {
              this.onAction(action.actionId);
            })
        }, (action: CardAction) => this.card.cardId + '_' + action.actionId)
      }
      .width('100%')
      .margin({ top: 12 })
    }
  }

  @Builder
  editPanel() {
    Column() {
      Text('要改哪一处？改完会重新走「比较 → 确认」，旧确认令牌同时失效。')
        .fontSize(12)
        .fontColor('#34495E')
        .width('100%')
        .margin({ top: 12 })

      ForEach(this.formFields, (key: string, index: number) => {
        this.formFieldView(key)
      }, (key: string, index: number) => 'edit_' + key + String(index))

      Row() {
        Button('取消修改')
          .fontSize(13)
          .height(38)
          .backgroundColor('#EEF1F6')
          .fontColor('#34495E')
          .borderRadius(19)
          .enabled(!this.busy)
          .onClick(() => {
            this.cancelEdit();
          })
        Button(this.busy ? '提交中…' : '保存修改')
          .fontSize(13)
          .height(38)
          .backgroundColor('#2F6FDE')
          .fontColor('#FFFFFF')
          .borderRadius(19)
          .margin({ left: 8 })
          .enabled(!this.busy)
          .onClick(() => {
            this.handleEditSubmit();
          })
      }
      .width('100%')
      .justifyContent(FlexAlign.End)
      .margin({ top: 12 })
    }
    .width('100%')
  }

  @Builder
  activeCard() {
    Column() {
      Row() {
        Text(this.card.title)
          .fontSize(17)
          .fontWeight(FontWeight.Medium)
          .fontColor('#101A2B')
          .layoutWeight(1)
        Text(this.kindLabel())
          .fontSize(11)
          .fontColor('#3B6FD4')
          .backgroundColor('#EAF1FE')
          .borderRadius(4)
          .padding({ left: 6, right: 6, top: 2, bottom: 2 })
      }
      .width('100%')

      ForEach(this.card.blocks, (block: CardBlock, blockIndex: number) => {
        this.blockView(block)
      }, (block: CardBlock, blockIndex: number) => this.card.cardId + '_' + this.stage
        + '_' + String(blockIndex))

      if (this.warnings.length > 0) {
        Column() {
          ForEach(this.warnings, (line: string, index: number) => {
            Text('· ' + line)
              .fontSize(11)
              .fontColor('#8A6D00')
              .width('100%')
          }, (line: string, index: number) => 'warn_' + String(index))
        }
        .width('100%')
        .padding(10)
        .margin({ top: 10 })
        .backgroundColor('#FFF9E6')
        .borderRadius(8)
      }

      if (this.violations.length > 0) {
        Column() {
          ForEach(this.violations, (line: string, index: number) => {
            Text('· ' + line)
              .fontSize(11)
              .fontColor('#D9480F')
              .width('100%')
          }, (line: string, index: number) => 'violation_' + String(index))
        }
        .width('100%')
        .padding(10)
        .margin({ top: 10 })
        .backgroundColor('#FFF0EB')
        .borderRadius(8)
      }

      if (this.stage === 'edit') {
        this.editPanel()
      } else {
        this.actionRow()
      }
    }
    .width('100%')
    .padding(16)
    .margin({ top: 12 })
    .backgroundColor('#FFFFFF')
    .borderRadius(14)
    .shadow({ radius: 10, color: '#14000000', offsetX: 0, offsetY: 2 })
  }

  @Builder
  detailPanel() {
    Column() {
      if (this.showAssumptions) {
        Text('系统初次理解的假设（可能已被你的回答覆盖）：' + this.assumptionsText)
          .fontSize(10)
          .fontColor('#8A9BB3')
          .width('100%')
      }
      if (this.notesText.length > 0) {
        Text('系统注记：' + this.notesText)
          .fontSize(10)
          .fontColor('#2F9E44')
          .width('100%')
          .margin({ top: 4 })
      }
    }
    .width('100%')
    .padding(10)
    .margin({ top: 12 })
    .backgroundColor('#FFFFFF')
    .borderRadius(10)
  }

  build() {
    Column() {
      this.header()

      Scroll(this.scroller) {
        Column() {
          this.stepper()

          if (this.stage === 'idle') {
            this.goalEditor()
          } else {
            this.goalSummary()
          }

          this.statusArea()

          if (this.hasCard) {
            this.activeCard()
          }

          if (this.showAssumptions || this.notesText.length > 0) {
            this.detailPanel()
          }

          if (this.assistantStreamText.length > 0 || this.toolProgressText.length > 0 || this.streamText.length > 0) {
            Column() {
              if (this.assistantStreamText.length > 0) {
                Text('助理流式进展：' + this.assistantStreamText)
                  .fontSize(11)
                  .fontColor('#34495E')
                  .width('100%')
              }
              if (this.toolProgressText.length > 0) {
                Text('执行进度：' + this.toolProgressText)
                  .fontSize(11)
                  .fontColor('#2F6FDE')
                  .width('100%')
                  .margin({ top: 4 })
              }
              if (this.streamText.length > 0) {
                Text(this.streamText)
                  .fontSize(10)
                  .fontColor('#A6B4C8')
                  .width('100%')
                  .margin({ top: 4 })
              }
            }
            .width('100%')
            .padding(10)
            .margin({ top: 12 })
            .backgroundColor('#FFFFFF')
            .borderRadius(10)
          }
        }
        .width('100%')
        .padding({ left: 16, right: 16, bottom: 32 })
      }
      .layoutWeight(1)
      .width('100%')
      .align(Alignment.Top)
    }
    .width('100%')
    .height('100%')
    .backgroundColor('#F2F5FA')
  }
}
