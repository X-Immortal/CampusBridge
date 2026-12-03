// M3 压测：四类场景 + P50/P95/P99 + 错误率 + 吞吐 + 门禁判定，报告落 evals/reports/load-*.json
//
// 用法：
//   node evals/load/run-load.mjs --base http://127.0.0.1:8080
//   node evals/load/run-load.mjs --base http://127.0.0.1:8080 --scenario assistant
//   node evals/load/run-load.mjs --base http://127.0.0.1:8080 --scenario stream-live --concurrency 10
//   node evals/load/run-load.mjs --base http://127.0.0.1:8080 --mode measure --max-error-rate 0 --max-p95-ms 2000
//
// 场景：
//   assistant      N 并发 POST /api/assistant，每个请求走完整链路（追问→比较→确认→建单）
//   stream-replay  N 并发 GET /api/stream（SSE 历史回放），等 stream.end（兼容别名：stream）
//   stream-live    N 并发实时 SSE（先建连接再推进 answers→select→confirm，等实时 stream.end）
//   idempotency    同一 token + 同一 idempotencyKey 并发确认，必须只建一单
//
// 门禁选项：
//   --mode gate|measure       默认 gate；gate 未达标退出码 1，measure 仅记录指标与报告
//   --max-error-rate <pct>    允许最大错误率百分比，默认 0
//   --max-p95-ms <ms>         可选，允许最大 P95 延迟（毫秒）
//   --no-warmup               可选，跳过预热链路
//   --report-dir <dir>        可选，指定报告输出目录（默认 evals/reports）
//   --no-report               可选，不写入 JSON 报告文件
//
// 注意：压测会往 demo 库写入任务；请用 demo profile（H2），不要打生产库。

import { mkdir, writeFile } from 'node:fs/promises';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import {
  answerAssistant,
  confirmAssistant,
  demoValue,
  firstChoiceOption,
  prepareConfirmation,
  readSse,
  requireOk,
  runFullFlow,
  selectAssistant,
  startAssistant
} from '../lib/api.mjs';

const HERE = dirname(fileURLToPath(import.meta.url));
const REPORTS_DIR = join(HERE, '..', 'reports');
const GOAL = '我脚受伤了，今晚需要取三个快递，但不希望把宿舍号直接告诉陌生人';
const LIVE_HANDSHAKE_DELAY_MS = 50;
const SSE_TIMEOUT_MS = 20000;

function hasFlag(name) {
  return process.argv.includes(`--${name}`);
}

function argValue(name, fallback) {
  const prefix = `--${name}=`;
  for (let i = 2; i < process.argv.length; i += 1) {
    const token = process.argv[i];
    if (token === `--${name}`) {
      const next = process.argv[i + 1];
      if (next !== undefined && !next.startsWith('--')) {
        return next;
      }
      throw new Error(`参数 --${name} 缺少取值`);
    }
    if (token.startsWith(prefix)) {
      return token.slice(prefix.length);
    }
  }
  return fallback;
}

function parseNonNegativeNumber(raw, flagName) {
  const value = Number(raw);
  if (!Number.isFinite(value) || value < 0) {
    throw new Error(`参数 --${flagName} 必须是非负数字，收到：${raw}`);
  }
  return value;
}

function delay(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

function percentile(sorted, p) {
  if (sorted.length === 0) return 0;
  const index = Math.min(sorted.length - 1, Math.ceil(p * sorted.length) - 1);
  return sorted[Math.max(0, index)];
}

function summarize(name, durations, errors, wallMs, total, concurrency, extra = {}) {
  const sorted = [...durations].sort((a, b) => a - b);
  const success = durations.length;
  return {
    name,
    total,
    concurrency,
    success,
    errors: errors.length,
    errorRate: total === 0 ? 0 : Number(((errors.length / total) * 100).toFixed(2)),
    throughputPerSec: wallMs === 0 ? 0 : Number((success / (wallMs / 1000)).toFixed(2)),
    p50Ms: Number(percentile(sorted, 0.50).toFixed(1)),
    p95Ms: Number(percentile(sorted, 0.95).toFixed(1)),
    p99Ms: Number(percentile(sorted, 0.99).toFixed(1)),
    maxMs: Number((sorted[sorted.length - 1] || 0).toFixed(1)),
    wallMs: Number(wallMs.toFixed(1)),
    ...extra
  };
}

async function runWorkers(total, concurrency, worker) {
  const durations = [];
  const errors = [];
  let next = 0;
  const startedAt = performance.now();
  const workers = Array.from({ length: Math.min(concurrency, total) }, async () => {
    for (;;) {
      const index = next;
      next += 1;
      if (index >= total) return;
      const start = performance.now();
      try {
        await worker(index);
        durations.push(performance.now() - start);
      } catch (error) {
        errors.push({ index, message: error.message });
      }
    }
  });
  await Promise.all(workers);
  return { durations, errors, wallMs: performance.now() - startedAt };
}

async function driveRemainingFlow(base, sessionId, initialBody) {
  let body = initialBody;

  for (let round = 0; round < 4 && body?.card?.kind === 'clarification'; round += 1) {
    const unknowns = body.unknowns || [];
    if (unknowns.length === 0) break;
    const answers = unknowns.map((question) => ({
      field: question.field,
      value: demoValue(question.field)
    }));
    const response = await answerAssistant(base, sessionId, answers);
    body = requireOk(response, 'POST /answers');
  }

  if (body?.card?.kind === 'comparison') {
    const optionId = firstChoiceOption(body.card);
    if (optionId) {
      const response = await selectAssistant(base, sessionId, optionId);
      body = requireOk(response, 'POST /select');
    }
  }

  const token = body?.card?.token?.value ?? null;
  if (!token) {
    throw new Error('没有拿到确认令牌，链路停在 ' + (body?.state || 'unknown'));
  }

  const idempotencyKey = `load-live-${crypto.randomUUID()}`;
  const confirmation = await confirmAssistant(base, sessionId, token, idempotencyKey);
  const confirmBody = requireOk(confirmation, 'POST /confirm');
  if (confirmBody?.outcome !== 'OK' || confirmBody?.taskId == null) {
    throw new Error('实时流确认没有返回 OK/taskId');
  }
  return { sessionId, taskId: confirmBody.taskId, confirmation: confirmBody };
}

async function scenarioAssistant(base, count, concurrency) {
  const { durations, errors, wallMs } = await runWorkers(count, concurrency, async () => {
    const flow = await runFullFlow(base, GOAL);
    if (!flow.taskId) {
      throw new Error('完整链路没有 taskId');
    }
  });
  return summarize('assistant', durations, errors, wallMs, count, concurrency);
}

async function scenarioStreamReplay(base, count, concurrency) {
  const flow = await runFullFlow(base, GOAL);
  const firstFrames = [];
  let replayEventsReceived = 0;
  const { durations, errors, wallMs } = await runWorkers(count, concurrency, async () => {
    const { frames, aborted, firstFrameMs } = await readSse(base, flow.sessionId, {
      after: 0,
      timeoutMs: SSE_TIMEOUT_MS
    });
    replayEventsReceived += frames.length;
    if (aborted) {
      throw new Error('回放 SSE 超时或被中断');
    }
    if (frames.length === 0) {
      throw new Error('SSE 没有收到任何帧');
    }
    if (typeof firstFrameMs === 'number') {
      firstFrames.push(firstFrameMs);
    }
    const last = frames[frames.length - 1];
    if (last.data?.kind !== 'stream.end') {
      throw new Error('SSE 最后一帧不是 stream.end：' + String(last.data?.kind));
    }
  });
  firstFrames.sort((a, b) => a - b);
  return summarize('stream-replay', durations, errors, wallMs, count, concurrency, {
    metricType: 'replay',
    sessionId: flow.sessionId,
    replayFirstFrameP50Ms: Number(percentile(firstFrames, 0.50).toFixed(1)),
    replayFirstFrameP95Ms: Number(percentile(firstFrames, 0.95).toFixed(1)),
    replayEventsReceived
  });
}

async function scenarioStreamLive(base, count, concurrency) {
  const liveFirstFrames = [];
  let liveEventsReceived = 0;
  let liveCompleted = 0;

  const { durations, errors, wallMs } = await runWorkers(count, concurrency, async () => {
    const startResponse = await startAssistant(base, GOAL);
    const startBody = requireOk(startResponse, 'POST /api/assistant');
    const sessionId = startBody?.sessionId;
    if (!sessionId) {
      throw new Error('POST /api/assistant 没有返回 sessionId');
    }

    // 先建立实时 SSE 连接，再推进 answers → select → confirm，避免退化成纯历史回放。
    const ssePromise = readSse(base, sessionId, {
      after: 0,
      timeoutMs: SSE_TIMEOUT_MS
    });
    ssePromise.catch(() => {});

    await delay(LIVE_HANDSHAKE_DELAY_MS);

    const drivePromise = driveRemainingFlow(base, sessionId, startBody);
    const [, sseResult] = await Promise.all([drivePromise, ssePromise]);

    liveEventsReceived += sseResult.frames.length;
    if (sseResult.aborted) {
      throw new Error('实时 SSE 超时或被中断');
    }
    if (sseResult.frames.length === 0) {
      throw new Error('实时 SSE 没有收到任何帧');
    }
    if (typeof sseResult.firstFrameMs === 'number') {
      liveFirstFrames.push(sseResult.firstFrameMs);
    }
    const last = sseResult.frames[sseResult.frames.length - 1];
    if (last.data?.kind !== 'stream.end') {
      throw new Error('实时 SSE 最后一帧不是 stream.end：' + String(last.data?.kind));
    }
    liveCompleted += 1;
  });

  liveFirstFrames.sort((a, b) => a - b);
  return summarize('stream-live', durations, errors, wallMs, count, concurrency, {
    metricType: 'live',
    liveFirstFrameP50Ms: Number(percentile(liveFirstFrames, 0.50).toFixed(1)),
    liveFirstFrameP95Ms: Number(percentile(liveFirstFrames, 0.95).toFixed(1)),
    liveEventsReceived,
    liveCompleted,
    completeRate: count === 0 ? 0 : Number(((liveCompleted / count) * 100).toFixed(2))
  });
}

async function scenarioIdempotency(base, count, concurrency) {
  const prepared = await prepareConfirmation(base, GOAL);
  if (!prepared.token) {
    throw new Error('没有拿到确认令牌');
  }
  const idempotencyKey = `load-idem-${crypto.randomUUID()}`;
  const responses = [];
  const { durations, errors, wallMs } = await runWorkers(count, concurrency, async () => {
    const response = await confirmAssistant(
      base, prepared.sessionId, prepared.token, idempotencyKey);
    if (!response.ok) {
      throw new Error(`确认返回 HTTP ${response.status}`);
    }
    if (response.body?.outcome !== 'OK' || response.body?.taskId == null) {
      throw new Error('确认没有返回 OK/taskId');
    }
    responses.push(response.body);
  });
  const taskIds = [...new Set(responses.map((body) => String(body.taskId)))];
  const duplicateTasks = Math.max(0, taskIds.length - 1);
  return summarize('idempotency', durations, errors, wallMs, count, concurrency, {
    uniqueTaskIds: taskIds.length,
    duplicateTasks,
    replayedResponses: Math.max(0, responses.length - taskIds.length)
  });
}

function resolveScenarios(scenario) {
  if (scenario === 'all') {
    return ['assistant', 'stream-replay', 'stream-live', 'idempotency'];
  }
  const normalized = scenario === 'stream' ? 'stream-replay' : scenario;
  const allowed = new Set(['assistant', 'stream-replay', 'stream-live', 'idempotency']);
  if (!allowed.has(normalized)) {
    throw new Error(
      `未知 --scenario ${scenario}（assistant / stream-replay / stream-live / idempotency / all，兼容别名 stream）`);
  }
  return [normalized];
}

function evaluateGate(results, thresholds) {
  const failures = [];
  const { maxErrorRate, maxP95Ms } = thresholds;

  for (const [name, item] of Object.entries(results)) {
    const actualErrorRate = item.total > 0 ? (item.errors / item.total) * 100 : 0;
    const errorExceeded = maxErrorRate === 0
      ? item.errors > 0
      : (actualErrorRate > maxErrorRate || item.errorRate > maxErrorRate);
    if (errorExceeded) {
      failures.push({
        scenario: name,
        rule: 'errorRate',
        message: `错误数 ${item.errors}/${item.total}（错误率 ${item.errorRate}%，阈值 <= ${maxErrorRate}%）`
      });
    }
    if (item.total > 0 && item.success === 0) {
      failures.push({
        scenario: name,
        rule: 'zeroSuccess',
        message: `成功数为 0/${item.total}`
      });
    }
    if (name === 'idempotency' && (item.duplicateTasks > 0 || item.uniqueTaskIds !== 1)) {
      failures.push({
        scenario: name,
        rule: 'idempotency',
        message: `幂等校验失败：uniqueTaskIds=${item.uniqueTaskIds}（期望 1），duplicateTasks=${item.duplicateTasks}（期望 0）`
      });
    }
    if (maxP95Ms !== null && item.p95Ms > maxP95Ms) {
      failures.push({
        scenario: name,
        rule: 'maxP95Ms',
        message: `P95 延迟 ${item.p95Ms}ms 超过阈值 ${maxP95Ms}ms`
      });
    }
  }

  return failures;
}

async function main() {
  const base = argValue('base', 'http://127.0.0.1:8080');
  const scenario = argValue('scenario', 'all');
  const mode = argValue('mode', 'gate');
  if (mode !== 'gate' && mode !== 'measure') {
    throw new Error(`未知 --mode ${mode}（gate / measure）`);
  }

  const concurrencyOverride = parseNonNegativeNumber(argValue('concurrency', '0'), 'concurrency');
  const maxErrorRate = parseNonNegativeNumber(argValue('max-error-rate', '0'), 'max-error-rate');
  if (maxErrorRate > 100) {
    throw new Error(`参数 --max-error-rate 不能超过 100，收到：${maxErrorRate}`);
  }
  const maxP95Raw = argValue('max-p95-ms', null);
  const maxP95Ms = maxP95Raw === null ? null : parseNonNegativeNumber(maxP95Raw, 'max-p95-ms');
  const noWarmup = hasFlag('no-warmup');
  const noReport = hasFlag('no-report');
  const reportDir = argValue('report-dir', REPORTS_DIR);

  const selected = resolveScenarios(scenario);

  // 预热：先跑一条完整链路，避免第一波请求被 JVM/连接池冷启动污染。
  if (!noWarmup) {
    await runFullFlow(base, GOAL);
  }

  const defaults = {
    assistant: 50,
    'stream-replay': 20,
    'stream-live': 10,
    idempotency: 10
  };
  const results = {};
  for (const name of selected) {
    const count = concurrencyOverride > 0 ? concurrencyOverride : defaults[name];
    const startedAt = performance.now();
    if (name === 'assistant') {
      results.assistant = await scenarioAssistant(base, count, count);
    } else if (name === 'stream-replay') {
      results['stream-replay'] = await scenarioStreamReplay(base, count, count);
    } else if (name === 'stream-live') {
      results['stream-live'] = await scenarioStreamLive(base, count, count);
    } else {
      results.idempotency = await scenarioIdempotency(base, count, count);
    }
    const item = results[name];
    console.log(
      `[${name}] ${item.success}/${item.total} 成功, ${item.errors} 错误, `
      + `${item.throughputPerSec}/s, P50 ${item.p50Ms}ms, P95 ${item.p95Ms}ms, `
      + `P99 ${item.p99Ms}ms, 墙钟 ${item.wallMs}ms`);
    if (name === 'stream-replay') {
      console.log(
        `  metricType=${item.metricType}, 回放首帧 P50=${item.replayFirstFrameP50Ms}ms, `
        + `P95=${item.replayFirstFrameP95Ms}ms, 接收事件=${item.replayEventsReceived}`);
    } else if (name === 'stream-live') {
      console.log(
        `  metricType=${item.metricType}, 实时首帧 P50=${item.liveFirstFrameP50Ms}ms, `
        + `P95=${item.liveFirstFrameP95Ms}ms, 接收事件=${item.liveEventsReceived}, `
        + `完整到达率=${item.completeRate}%`);
    } else if (name === 'idempotency') {
      console.log(`  唯一 taskId=${item.uniqueTaskIds}, 重复建单=${item.duplicateTasks}`);
    }
    item.wallMsTotal = Number((performance.now() - startedAt).toFixed(1));
  }

  const thresholds = { maxErrorRate, maxP95Ms };
  const gateFailures = evaluateGate(results, thresholds);
  const gatePassed = gateFailures.length === 0;

  const report = {
    generatedAt: new Date().toISOString(),
    base,
    mode,
    scenario,
    selectedScenarios: selected,
    warmup: !noWarmup,
    concurrencyOverride: concurrencyOverride || null,
    defaults,
    thresholds,
    gatePassed,
    gateFailures,
    results
  };

  if (!noReport) {
    await mkdir(reportDir, { recursive: true });
    const stamp = new Date().toISOString().replace(/[:.]/g, '-');
    const file = join(reportDir, `load-${stamp}.json`);
    await writeFile(file, JSON.stringify(report, null, 2), 'utf8');
    console.log(`报告：${file}`);
  }

  if (!gatePassed) {
    const header = mode === 'gate'
      ? '门禁未通过（--mode gate）：'
      : '测量模式提示（--mode measure，不置非零退出码）：';
    console.error(header);
    for (const failure of gateFailures) {
      console.error(`  - [${failure.scenario}] ${failure.message}`);
    }
    if (mode === 'gate') {
      process.exitCode = 1;
    }
  }
}

main().catch((error) => {
  console.error('压测失败：' + error.message);
  process.exitCode = 1;
});
