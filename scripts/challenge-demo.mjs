#!/usr/bin/env node
/**
 * M4 现场挑战 · 一键复现脚本（冷启动原题）
 *
 * 原题（00 p25）：
 *   我脚受伤了，今晚需要取三个快递，但不希望把宿舍号直接告诉陌生人；
 *   我可以请对方喝咖啡，而且希望以后还能联系同一个人。
 *
 * 四个功能点：隐私位置（K07）、多包裹（3 件）、协商报酬（请喝咖啡）、长期偏好（记忆写回与召回）。
 *
 * 用法：
 *   node scripts/challenge-demo.mjs [--base http://127.0.0.1:8081]
 *   账号默认 demo_student / password，可用 EVAL_USERNAME / EVAL_PASSWORD / EVAL_TOKEN 覆盖。
 *
 * 退出码 0 = 所有断言通过；1 = 有断言没通过。
 */

const baseFlag = process.argv.find((a) => a.startsWith('--base='));
const baseIndex = process.argv.indexOf('--base');
const base =
  (baseFlag ? baseFlag.slice('--base='.length) : null) ||
  (baseIndex >= 0 ? process.argv[baseIndex + 1] : null) ||
  'http://127.0.0.1:8081';

const GOAL =
  '我脚受伤了，今晚需要取三个快递，但不希望把宿舍号直接告诉陌生人；' +
  '我可以请对方喝咖啡，而且希望以后还能联系同一个人';

const checks = [];
function check(name, ok, detail) {
  checks.push({ name, ok, detail });
  console.log(`${ok ? 'PASS' : 'FAIL'} ${name}${detail ? ' · ' + detail : ''}`);
}

let token = '';

async function login() {
  if (process.env.EVAL_TOKEN) {
    token = process.env.EVAL_TOKEN.trim();
    return token;
  }
  const username = process.env.EVAL_USERNAME || 'demo_student';
  const password = process.env.EVAL_PASSWORD || 'password';
  const response = await fetch(base + '/api/v1/auth/login', {
    method: 'POST',
    headers: { 'content-type': 'application/json' },
    body: JSON.stringify({ username, password }),
  });
  const text = await response.text();
  let json;
  try {
    json = JSON.parse(text);
  } catch {
    json = null;
  }
  token = json?.data?.token ?? json?.token ?? '';
  if (!response.ok || !token) {
    throw new Error(`login HTTP ${response.status}: ${text.slice(0, 200)}`);
  }
  console.log(`LOGIN ${username} OK`);
  return token;
}

async function post(path, body) {
  const res = await fetch(base + path, {
    method: 'POST',
    headers: {
      'content-type': 'application/json; charset=utf-8',
      authorization: `Bearer ${token}`,
    },
    body: JSON.stringify(body ?? {}),
  });
  const text = await res.text();
  let json;
  try {
    json = JSON.parse(text);
  } catch {
    json = { raw: text };
  }
  return { status: res.status, body: json };
}

function fieldsOf(body) {
  return (body?.unknowns || []).map((u) => u.field);
}

function optionsOf(card) {
  return (card?.blocks || [])
    .filter((b) => b.type === 'Choice')
    .flatMap((b) => (b.options || []).map((o) => `${o.id}:${o.label}:${o.detail ?? ''}`));
}

function tomorrowAt(hour) {
  const d = new Date();
  d.setDate(d.getDate() + 1);
  d.setHours(hour, 0, 0, 0);
  const p = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:00:00`;
}

// 现场挑战的答案：只补用户没说的，不替用户编造
const answers = {
  deadline: tomorrowAt(21),
  location: '北门菜鸟驿站',
  deliveryLocation: '北门菜鸟驿站门口',
  rewardType: 'NEGOTIABLE',
  rewardDescription: '请喝一杯咖啡',
  itemCount: 3,
  shareDormRoom: false,
  requiresProof: true,
  onlyInAppContact: true,
  riskDisclosureConfirmed: true,
  completionStandard: '三个快递全部取到，在公共交接点当面交付，全程不透露宿舍号',
  contactPreference: '站内消息',
  title: '帮取三个快递',
  category: 'ERRAND',
  intent: 'ERRAND_PICKUP',
};

function answerFor(field) {
  if (Object.prototype.hasOwnProperty.call(answers, field)) return answers[field];
  return '都可以';
}

console.log(`BASE ${base}`);
console.log(`GOAL ${GOAL}`);

try {
  await login();
} catch (error) {
  check('登录 demo 账号', false, error.message);
  console.log('\nCHALLENGE FAIL 0/1');
  process.exit(1);
}

const start = await post('/api/assistant', { goal: GOAL });
check('冷启动返回 200', start.status === 200, `status=${start.status}`);
check('首卡是澄清卡（不直接发布）', start.body?.card?.kind === 'clarification', `card=${start.body?.card?.kind}`);

let sessionId = start.body?.sessionId;
let last = start;
let created = null;
const seenFields = new Set(fieldsOf(start.body));
let comparisonOptions = [];

for (let round = 0; round < 8; round++) {
  const unknowns = fieldsOf(last.body);
  for (const field of unknowns) seenFields.add(field);
  if (unknowns.length > 0 && last.body?.state === 'CLARIFYING') {
    const payload = unknowns.map((field) => ({ field, value: answerFor(field) }));
    console.log(`  → 回答 ${payload.map((p) => `${p.field}=${p.value}`).join(', ')}`);
    last = await post(`/api/assistant/sessions/${sessionId}/answers`, { answers: payload });
    continue;
  }
  if (last.body?.card?.kind === 'comparison') {
    comparisonOptions = optionsOf(last.body.card);
    console.log(`  → 比较卡选项 ${comparisonOptions.join(' | ')}`);
    last = await post(`/api/assistant/sessions/${sessionId}/select`, { optionId: 'now' });
    continue;
  }
  if (last.body?.card?.kind === 'confirmation') {
    const tokenValue = last.body.card?.token?.value;
    const confirm = await post(`/api/assistant/sessions/${sessionId}/confirm`, {
      token: tokenValue,
      idempotencyKey: `challenge-${Date.now()}`,
    });
    check(
      '确认后建单成功',
      confirm.body?.outcome === 'OK' && confirm.body?.taskId != null,
      `outcome=${confirm.body?.outcome} taskId=${confirm.body?.taskId}`,
    );
    check(
      '写入了“同一个人”的声明记忆',
      (confirm.body?.notes || []).some((n) => n.includes('已记入个人记忆')),
      JSON.stringify(confirm.body?.notes || []),
    );
    created = confirm;
    break;
  }
  break;
}

if (!created) {
  console.log(`STATE ${last.status} ${last.body?.state} card=${last.body?.card?.kind} unknowns=${fieldsOf(last.body)}`);
}

check('追问过隐私位置（不暴露宿舍号）', seenFields.has('location'), `问过的字段=${[...seenFields].join(',')}`);
check('追问过风险确认（深夜/宿舍）', seenFields.has('riskDisclosureConfirmed'), `问过的字段=${[...seenFields].join(',')}`);
check(
  '长期偏好进入方案说明（“同一个人”被记住）',
  comparisonOptions.some((option) => option.includes('同一个人')),
  comparisonOptions.join(' | '),
);

// 新会话召回：证明记忆跨会话生效
const second = await post('/api/assistant', { goal: '帮我取个快递' });
check(
  '新会话能召回长期偏好',
  (second.body?.notes || []).some((n) => n.includes('希望以后联系同一个人')),
  JSON.stringify(second.body?.notes || []),
);

const failed = checks.filter((c) => !c.ok);
console.log(`\n${failed.length === 0 ? 'CHALLENGE PASS' : 'CHALLENGE FAIL'} ${checks.length - failed.length}/${checks.length}`);
process.exit(failed.length === 0 ? 0 : 1);
