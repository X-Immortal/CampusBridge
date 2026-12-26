import { Feed, highlight, Query } from '../../entry/src/main/ets/discovery/query'
import type { DiscoveryApi } from '../../entry/src/main/ets/business/api'
import assert from 'node:assert/strict'
import test from 'node:test'
import { CodePurpose, CodeResend } from '../../entry/src/main/ets/account/codeResend'
import { emailError, nicknameError, passwordError } from '../../entry/src/main/ets/account/validation'
import { clock, codePointCount, place, relative, remaining, reward, timestamp } from '../../entry/src/main/ets/business/format'

test('注册和重置密码校验与 Web 一致，昵称按 Unicode 码点计数', () => {
  assert.equal(emailError('sample@example.invalid'), '')
  assert.ok(emailError('a@b'))
  assert.ok(emailError('a'.repeat(110) + '@example.invalid'))
  assert.ok(passwordError('password', 'password'))
  assert.ok(passwordError('12345678', '12345678'))
  assert.ok(passwordError('Welcome1', 'Welcome2'))
  assert.equal(passwordError('Welcome1!', 'Welcome1!'), '')
  assert.equal(codePointCount('读书🌱𠮷'), 4)
  assert.equal(nicknameError('🌱'.repeat(20)), '')
  assert.ok(nicknameError('🌱'.repeat(21)))
  assert.ok(nicknameError(' 同学'))
})

test('验证码重发按用途和邮箱分别计时，切回同一地址延续剩余时间', () => {
  const codes = new CodeResend()
  const address = 'reader@campusbridge.test'
  const { Register, Reset, Change } = CodePurpose
  codes.remember(Register, address, 60, 0)
  assert.equal(codes.remaining(Register, ' Reader@CampusBridge.Test ', 7300), 53)
  assert.equal(codes.remaining(Register, 'other@campusbridge.test', 7300), 0)
  assert.equal(codes.remaining(Reset, address, 7300), 0)
  codes.remember(Change, address, 125, 8000)
  assert.equal(codes.remaining(Change, address, 9000), 124)
  assert.equal(codes.remaining(Register, address, 9000), 51)
  assert.equal(codes.remaining(Register, address, 61000), 0)
  codes.clear()
  assert.equal(codes.remaining(Change, address, 62000), 0)
})

test('校园时间按东八区解析，跨日和截止边界一致', () => {
  const now = Date.parse('2026-12-25T16:00:00Z')
  assert.equal(timestamp('2026-12-26T00:00:00'), now)
  assert.equal(timestamp('2026-12-26T00:00:00+08:00'), now)
  assert.equal(relative('2026-12-25T23:20:00', now), '40 分钟前')
  assert.equal(remaining('2026-12-26T00:00:01', now), '招募还剩 1 分钟')
  assert.equal(remaining('2026-12-26T00:00:00', now), '招募已截止')
  assert.equal(clock('2026-12-26T00:00:00'), '2026-12-26 00:00')
  assert.equal(remaining(undefined), '')
})

test('列表与任务详情共用地点及报酬格式', () => {
  assert.equal(place({ campus: '鼓楼', location: '图书馆', deliveryLocation: '北门' }), '鼓楼 · 图书馆 → 北门')
  assert.equal(place({ campus: '仙林' }), '仙林')
  assert.equal(reward('ONLINE', 5.5), '¥5.5')
  assert.equal(reward('OFFLINE', 0), '线下协商')
  assert.equal(reward('FREE'), '无偿互助')
})

test('切换搜索范围时保留来源，任务筛选和帖子话题互斥', async () => {
  const filters = new Query().select(Feed.Tasks)
  filters.category = 'TUTORING'
  filters.campus = '仙林'
  filters.reward = 'ONLINE'
  filters.following = true
  const calls: Parameters<DiscoveryApi['listContent']>[] = []
  const api = {
    async listContent(...params: Parameters<DiscoveryApi['listContent']>) {
      calls.push(params)
      return { data: { data: { items: [], total: 0 } } }
    }
  } as unknown as DiscoveryApi
  const search = new Query(filters)
  await search.fetch(api, ' PID ', 1)
  assert.deepEqual(calls[0], ['PID', undefined, ['TASK'], true, 'TUTORING', '仙林', 'ONLINE', 'DEADLINE', 1, 15])
  const posts = search.select(Feed.Posts)
  posts.tag = '闲置'
  await posts.fetch(api, '', 2)
  assert.deepEqual(calls[1], [undefined, '闲置', ['POST'], true, undefined, undefined, undefined, 'CREATED_AT', 2, 15])
  assert.equal(posts.select(Feed.Tasks).tag, '')
  assert.equal(posts.select(Feed.People).following, false)
  assert.equal(filters.campus, '仙林')
})

test('搜索结果保留命中词大小写，并从靠近命中处的句子开始展示摘要', () => {
  assert.deepEqual(highlight('学校'.repeat(19) + '。AI 或 ai', 'ai', true), [
    { text: 'AI', hit: true }, { text: ' 或 ', hit: false }, { text: 'ai', hit: true }
  ])
  assert.equal(highlight('🌱'.repeat(35) + 'C++', 'C++', true)[0].text, '…' + '🌱'.repeat(15))
  assert.deepEqual(highlight('音乐节', ''), [{ text: '音乐节', hit: false }])
})
