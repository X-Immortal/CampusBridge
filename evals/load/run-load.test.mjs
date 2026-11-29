import assert from 'node:assert/strict';
import { execFile } from 'node:child_process';
import { mkdtemp, readdir, readFile, rm } from 'node:fs/promises';
import http from 'node:http';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';

const HERE = dirname(fileURLToPath(import.meta.url));
const SCRIPT_PATH = join(HERE, 'run-load.mjs');

function runLoadCli(args) {
  return new Promise((resolve, reject) => {
    execFile(process.execPath, [SCRIPT_PATH, ...args], {
      timeout: 30000
    }, (error, stdout, stderr) => {
      if (error && typeof error.code !== 'number') {
        reject(error);
        return;
      }
      resolve({
        exitCode: error ? error.code : 0,
        stdout,
        stderr
      });
    });
  });
}

async function readSingleReport(reportDir) {
  const files = (await readdir(reportDir)).filter((name) => name.endsWith('.json'));
  assert.equal(files.length, 1, `期望恰好生成 1 份报告，实际：${files.join(', ')}`);
  const content = await readFile(join(reportDir, files[0]), 'utf8');
  return JSON.parse(content);
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    req.on('data', (chunk) => chunks.push(chunk));
    req.on('end', () => {
      const text = Buffer.concat(chunks).toString('utf8');
      resolve(text ? JSON.parse(text) : {});
    });
    req.on('error', reject);
  });
}

function writeJson(res, statusCode, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(statusCode, {
    'content-type': 'application/json; charset=utf-8',
    'content-length': Buffer.byteLength(body)
  });
  res.end(body);
}

function formatSseFrame(event) {
  return `id: ${event.sequence}\nevent: message\ndata: ${JSON.stringify(event)}\n\n`;
}

async function createMockServer(options = {}) {
  const {
    failAfterWarmup = false,
    duplicateTaskIdsOnConfirm = false,
    confirmDelayMs = 0
  } = options;

  let sessionSeq = 0;
  let taskSeq = 1000;
  let completedFlows = 0;
  const sessions = new Map();
  const activeStreams = new Set();

  function appendEvent(session, kind, payload = {}) {
    const event = {
      protocol: 'campushub.stream.v1',
      eventId: `evt-${session.id}-${session.events.length + 1}`,
      sequence: session.events.length + 1,
      sessionId: session.id,
      timestamp: new Date().toISOString(),
      kind,
      payload
    };
    session.events.push(event);
    const frame = formatSseFrame(event);
    for (const res of [...session.subscribers]) {
      res.write(frame);
      session.liveFramesPushed += 1;
      if (kind === 'stream.end') {
        res.end();
        session.subscribers.delete(res);
        activeStreams.delete(res);
      }
    }
    if (kind === 'stream.end') {
      session.ended = true;
    }
    return event;
  }

  const MOCK_TOKEN = 'mock-load-test-jwt';

  const server = http.createServer(async (req, res) => {
    const url = new URL(req.url, 'http://127.0.0.1');
    const path = url.pathname;

    if (req.method === 'POST' && path === '/api/v1/auth/login') {
      await readJsonBody(req);
      writeJson(res, 200, {
        code: 'SUCCESS',
        message: 'OK',
        data: { token: MOCK_TOKEN }
      });
      return;
    }

    if (path.startsWith('/api/assistant') || path === '/api/stream') {
      if (req.headers.authorization !== `Bearer ${MOCK_TOKEN}`) {
        writeJson(res, 401, {
          code: 'AUTH_001_UNAUTHORIZED',
          message: 'Missing or invalid JWT token'
        });
        return;
      }
    }

    if (req.method === 'POST' && path === '/api/assistant') {
      await readJsonBody(req);
      if (failAfterWarmup && completedFlows >= 1) {
        writeJson(res, 500, { error: 'injected server failure after warmup' });
        return;
      }
      sessionSeq += 1;
      const sessionId = `mock-sess-${sessionSeq}`;
      const session = {
        id: sessionId,
        token: `tok-${sessionId}`,
        events: [],
        subscribers: new Set(),
        ended: false,
        selectReceived: false,
        confirmReceived: false,
        sseConnected: false,
        sseConnectedBeforeSelect: false,
        sseConnectedBeforeConfirm: false,
        liveFramesPushed: 0,
        idempotencyMap: new Map()
      };
      sessions.set(sessionId, session);
      appendEvent(session, 'session.started', { step: 'start' });
      writeJson(res, 200, {
        sessionId,
        state: 'CLARIFYING',
        outcome: 'OK',
        unknowns: [{ field: 'deadline', question: '截止时间' }],
        card: { kind: 'clarification', blocks: [] }
      });
      return;
    }

    const answerMatch = path.match(/^\/api\/assistant\/sessions\/([^/]+)\/answers$/);
    if (req.method === 'POST' && answerMatch) {
      await readJsonBody(req);
      const session = sessions.get(decodeURIComponent(answerMatch[1]));
      if (!session) {
        writeJson(res, 404, { error: 'session not found' });
        return;
      }
      appendEvent(session, 'card.rendered', { step: 'answers', cardKind: 'comparison' });
      writeJson(res, 200, {
        sessionId: session.id,
        state: 'COMPARING',
        outcome: 'OK',
        unknowns: [],
        card: {
          kind: 'comparison',
          blocks: [
            {
              type: 'Choice',
              options: [{ id: 'opt-safe', label: '宿舍楼东门交付' }]
            }
          ]
        }
      });
      return;
    }

    const selectMatch = path.match(/^\/api\/assistant\/sessions\/([^/]+)\/select$/);
    if (req.method === 'POST' && selectMatch) {
      await readJsonBody(req);
      const session = sessions.get(decodeURIComponent(selectMatch[1]));
      if (!session) {
        writeJson(res, 404, { error: 'session not found' });
        return;
      }
      session.selectReceived = true;
      appendEvent(session, 'card.rendered', { step: 'select', cardKind: 'confirmation' });
      writeJson(res, 200, {
        sessionId: session.id,
        state: 'CONFIRMING',
        outcome: 'OK',
        card: {
          kind: 'confirmation',
          token: { value: session.token },
          blocks: []
        }
      });
      return;
    }

    const confirmMatch = path.match(/^\/api\/assistant\/sessions\/([^/]+)\/confirm$/);
    if (req.method === 'POST' && confirmMatch) {
      const body = await readJsonBody(req);
      const session = sessions.get(decodeURIComponent(confirmMatch[1]));
      if (!session) {
        writeJson(res, 404, { error: 'session not found' });
        return;
      }
      if (confirmDelayMs > 0) {
        await new Promise((resolve) => setTimeout(resolve, confirmDelayMs));
      }
      session.confirmReceived = true;
      let taskId;
      if (duplicateTaskIdsOnConfirm) {
        taskSeq += 1;
        taskId = taskSeq;
      } else {
        const key = String(body.idempotencyKey || '');
        if (!session.idempotencyMap.has(key)) {
          taskSeq += 1;
          session.idempotencyMap.set(key, taskSeq);
        }
        taskId = session.idempotencyMap.get(key);
      }
      if (!session.ended) {
        appendEvent(session, 'task.created', { taskId });
        appendEvent(session, 'stream.end', { reason: 'done', taskId });
      }
      completedFlows += 1;
      writeJson(res, 200, {
        sessionId: session.id,
        state: 'CREATED',
        outcome: 'OK',
        taskId
      });
      return;
    }

    if (req.method === 'GET' && path === '/api/stream') {
      const sessionId = url.searchParams.get('sessionId') || '';
      const after = Number(url.searchParams.get('after') || '0');
      const session = sessions.get(sessionId);
      if (!session) {
        writeJson(res, 404, { error: 'session not found' });
        return;
      }
      session.sseConnected = true;
      if (!session.selectReceived) {
        session.sseConnectedBeforeSelect = true;
      }
      if (!session.confirmReceived) {
        session.sseConnectedBeforeConfirm = true;
      }

      res.writeHead(200, {
        'content-type': 'text/event-stream; charset=utf-8',
        'cache-control': 'no-cache',
        connection: 'keep-alive'
      });
      res.flushHeaders();

      for (const event of session.events) {
        if (event.sequence > after) {
          res.write(formatSseFrame(event));
        }
      }

      if (session.ended) {
        res.end();
        return;
      }

      session.subscribers.add(res);
      activeStreams.add(res);
      req.on('close', () => {
        session.subscribers.delete(res);
        activeStreams.delete(res);
      });
      return;
    }

    writeJson(res, 404, { error: `unhandled route ${req.method} ${path}` });
  });

  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();

  return {
    base: `http://127.0.0.1:${port}`,
    sessions,
    async close() {
      for (const res of activeStreams) {
        res.end();
      }
      activeStreams.clear();
      await new Promise((resolve) => server.close(resolve));
    }
  };
}

test('放行预热后正式测量全 500：gate 模式退出码 1 且 gatePassed=false，measure 模式退出码 0', async () => {
  const gateServer = await createMockServer({ failAfterWarmup: true });
  const gateDir = await mkdtemp(join(tmpdir(), 'cb-load-gate-'));
  try {
    const gateRes = await runLoadCli([
      '--base', gateServer.base,
      '--scenario', 'assistant',
      '--concurrency', '3',
      '--report-dir', gateDir
    ]);
    assert.equal(gateRes.exitCode, 1, `默认 gate 模式应返回退出码 1，stderr=${gateRes.stderr}`);
    const gateReport = await readSingleReport(gateDir);
    assert.equal(gateReport.mode, 'gate');
    assert.equal(gateReport.gatePassed, false);
    assert.ok(gateReport.gateFailures.length > 0);
    assert.equal(gateReport.results.assistant.errors, 3);
    assert.equal(gateReport.results.assistant.success, 0);
  } finally {
    await gateServer.close();
    await rm(gateDir, { recursive: true, force: true });
  }

  const measureServer = await createMockServer({ failAfterWarmup: true });
  const measureDir = await mkdtemp(join(tmpdir(), 'cb-load-measure-'));
  try {
    const measureRes = await runLoadCli([
      '--base', measureServer.base,
      '--scenario', 'assistant',
      '--concurrency', '3',
      '--mode', 'measure',
      '--report-dir', measureDir
    ]);
    assert.equal(measureRes.exitCode, 0, `measure 模式应返回退出码 0，stderr=${measureRes.stderr}`);
    const measureReport = await readSingleReport(measureDir);
    assert.equal(measureReport.mode, 'measure');
    assert.equal(measureReport.gatePassed, false);
    assert.ok(measureReport.gateFailures.length > 0);
    assert.equal(measureReport.results.assistant.errors, 3);
    assert.equal(measureReport.results.assistant.success, 0);
  } finally {
    await measureServer.close();
    await rm(measureDir, { recursive: true, force: true });
  }
});

test('idempotency 场景返回多个不同 taskId：gate 模式检测到 duplicateTasks > 0 并返回退出码 1', async () => {
  const server = await createMockServer({ duplicateTaskIdsOnConfirm: true });
  const reportDir = await mkdtemp(join(tmpdir(), 'cb-load-idem-'));
  try {
    const res = await runLoadCli([
      '--base', server.base,
      '--scenario', 'idempotency',
      '--concurrency', '4',
      '--no-warmup',
      '--report-dir', reportDir
    ]);
    assert.equal(res.exitCode, 1, `幂等失效时 gate 模式应返回 1，stderr=${res.stderr}`);
    const report = await readSingleReport(reportDir);
    assert.equal(report.mode, 'gate');
    assert.equal(report.gatePassed, false);
    assert.ok(report.results.idempotency.duplicateTasks > 0);
    assert.ok(report.results.idempotency.uniqueTaskIds > 1);
    assert.ok(report.gateFailures.some((f) => f.scenario === 'idempotency' && f.rule === 'idempotency'));
  } finally {
    await server.close();
    await rm(reportDir, { recursive: true, force: true });
  }
});

test('stream-live 场景实时推送至 stream.end：gate 模式通过退出码 0 且记录 metricType=live', async () => {
  const server = await createMockServer();
  const reportDir = await mkdtemp(join(tmpdir(), 'cb-load-live-'));
  try {
    const res = await runLoadCli([
      '--base', server.base,
      '--scenario', 'stream-live',
      '--concurrency', '3',
      '--no-warmup',
      '--report-dir', reportDir
    ]);
    assert.equal(res.exitCode, 0, `stream-live 应通过门禁，stderr=${res.stderr}`);
    const report = await readSingleReport(reportDir);
    assert.equal(report.mode, 'gate');
    assert.equal(report.gatePassed, true);
    assert.deepEqual(report.gateFailures, []);

    const live = report.results['stream-live'];
    assert.ok(live, '报告应包含 stream-live 结果');
    assert.equal(live.metricType, 'live');
    assert.equal(live.success, 3);
    assert.equal(live.errors, 0);
    assert.equal(live.completeRate, 100);
    assert.equal(live.liveCompleted, 3);
    assert.ok(live.liveEventsReceived >= 15, `期望至少 15 条实时事件，实际 ${live.liveEventsReceived}`);
    assert.equal(typeof live.liveFirstFrameP50Ms, 'number');
    assert.equal(typeof live.liveFirstFrameP95Ms, 'number');

    const observed = [...server.sessions.values()];
    assert.equal(observed.length, 3);
    for (const session of observed) {
      assert.equal(session.sseConnectedBeforeSelect, true, `${session.id} SSE 应在 /select 前连接`);
      assert.equal(session.sseConnectedBeforeConfirm, true, `${session.id} SSE 应在 /confirm 前连接`);
      assert.ok(session.liveFramesPushed >= 3, `${session.id} 应通过打开的实时连接收到推送帧`);
    }
  } finally {
    await server.close();
    await rm(reportDir, { recursive: true, force: true });
  }
});

test('兼容 --scenario stream 映射到 stream-replay，且 --max-p95-ms 超限时 gate 模式退出码 1', async () => {
  const server = await createMockServer({ confirmDelayMs: 60 });
  const replayDir = await mkdtemp(join(tmpdir(), 'cb-load-replay-'));
  const p95Dir = await mkdtemp(join(tmpdir(), 'cb-load-p95-'));
  try {
    const replayRes = await runLoadCli([
      '--base', server.base,
      '--scenario', 'stream',
      '--concurrency', '2',
      '--no-warmup',
      '--report-dir', replayDir
    ]);
    assert.equal(replayRes.exitCode, 0, `stream-replay 应通过门禁，stderr=${replayRes.stderr}`);
    const replayReport = await readSingleReport(replayDir);
    assert.equal(replayReport.gatePassed, true);
    const replay = replayReport.results['stream-replay'];
    assert.ok(replay, '--scenario stream 应映射到 results["stream-replay"]');
    assert.equal(replay.metricType, 'replay');
    assert.equal(typeof replay.replayFirstFrameP50Ms, 'number');
    assert.equal(typeof replay.replayFirstFrameP95Ms, 'number');

    const p95Res = await runLoadCli([
      '--base', server.base,
      '--scenario', 'assistant',
      '--concurrency', '2',
      '--no-warmup',
      '--max-p95-ms', '10',
      '--report-dir', p95Dir
    ]);
    assert.equal(p95Res.exitCode, 1, `超过 --max-p95-ms 时 gate 模式应返回 1，stderr=${p95Res.stderr}`);
    const p95Report = await readSingleReport(p95Dir);
    assert.equal(p95Report.gatePassed, false);
    assert.equal(p95Report.thresholds.maxP95Ms, 10);
    assert.ok(p95Report.gateFailures.some((f) => f.scenario === 'assistant' && f.rule === 'maxP95Ms'));

    const allRes = await runLoadCli([
      '--base', server.base,
      '--scenario', 'all',
      '--concurrency', '2',
      '--no-warmup',
      '--no-report'
    ]);
    assert.equal(allRes.exitCode, 0, `--scenario all 应包含四个场景并全部通过，stderr=${allRes.stderr}`);
    assert.match(allRes.stdout, /\[assistant\]/);
    assert.match(allRes.stdout, /\[stream-replay\]/);
    assert.match(allRes.stdout, /\[stream-live\]/);
    assert.match(allRes.stdout, /\[idempotency\]/);
  } finally {
    await server.close();
    await rm(replayDir, { recursive: true, force: true });
    await rm(p95Dir, { recursive: true, force: true });
  }
});
