import { uuid } from '../uuid'
import assert from 'node:assert/strict'
import { taskDetail } from '../fixtures'
import type { Page } from 'playwright'
import type { Schema } from '@/api/types'
import { browserTest, button, conflict, formData, image, mockOpenDispute, result } from './fixture'

type Task = Schema<'TaskDetailView'>
const open = taskDetail({
  requesterId: uuid(4), requesterName: '小林', termsVersion: 3, rewardType: 'ONLINE', rewardAmount: 10, escrowStatus: 'FROZEN'
})
const working = {
  ...open, myRole: 'PROVIDER', providerId: uuid(2), providerName: '小陈',
  status: 'IN_PROGRESS', cancellationAt: '2099-03-06T12:00:00'
} satisfies Task
const owner = { myRole: 'REQUESTER', requesterId: uuid(2), requesterName: '小陈' } as const
const proof: Schema<'CompletionProofView'> = {
  id: uuid(8), taskId: uuid(1), submitterId: uuid(4), description: '包裹已送到', submittedAt: '2099-03-04T14:00:00',
  deliveryDeadline: open.deliveryDeadline, rejectedAt: null, rejectReason: null
}
const checking = {
  ...open, ...owner, providerId: uuid(4), providerName: '小林', status: 'PENDING_CONFIRMATION',
  submissions: [{ proof, attachments: [] }], autoConfirmAt: '2099-03-06T14:00:00'
} satisfies Task

async function detail(page: Page, task: Task) {
  await page.route(`**/api/v1/tasks/${uuid(1)}`, route => result(route, task))
  await page.goto(`/tasks/${uuid(1)}`)
}

browserTest('新任务核对冻结额，余额不足时禁止发布，确认后进入新任务', async page => {
  await page.clock.install({ time: new Date('2099-03-03T10:00:00+08:00') })
  const writes: unknown[] = []
  await page.route('**/api/v1/tasks', route => {
    writes.push(route.request().postDataJSON())
    return result(route, { id: uuid(1) })
  })
  await page.route(`**/api/v1/tasks/${uuid(1)}`, route => result(route, { ...open, ...owner }))
  await page.goto('/tasks/new')
  await page.getByText('跑腿取送', { exact: true }).click()
  await page.getByLabel('任务标题').fill(open.title)
  await page.getByLabel('任务说明', { exact: true }).fill(open.description)
  await page.getByLabel('验收要求', { exact: true }).fill(open.completionStandard)
  await page.getByText('仙林', { exact: true }).click()
  await page.getByLabel('取件地点').fill(open.location)
  for (const [label, date] of [['招募截止', '2099/03/04 12:00'], ['交付截止', '2099/03/05 12:00']]) {
    const field = page.getByLabel(label + '，必填')
    await field.fill(date)
    await field.press('Enter')
  }
  await page.getByText('积分支付', { exact: true }).click()
  const amount = page.getByRole('spinbutton')
  await amount.fill('81')
  await amount.blur()
  await page.getByText(/可用积分不足/).waitFor()
  const preview = button(page, '核对并发布')
  assert.ok(await preview.isDisabled())
  await amount.fill('10')
  await amount.blur()
  await preview.click()
  await page.getByRole('dialog').getByText(/冻结 10 积分，还可用 70 积分/).waitFor()
  assert.deepEqual(writes, [])
  await button(page, '确认发布任务').click()
  await page.waitForURL(`/tasks/${uuid(1)}`)
  assert.deepEqual(writes, [{
    title: open.title, category: 'ERRAND', matchingMode: 'DIRECT_ACCEPT', description: open.description,
    campus: '仙林', location: open.location, completionStandard: open.completionStandard, requiresProof: false,
    deadline: open.deadline, deliveryDeadline: open.deliveryDeadline, rewardType: 'ONLINE', rewardAmount: 10
  }])
})

browserTest('编辑约定遇到冲突时保留本地修改，禁止用旧版本重复保存', async page => {
  await page.clock.install({ time: new Date('2099-03-03T10:00:00+08:00') })
  const writes: unknown[] = []
  await page.route(`**/api/v1/tasks/${uuid(1)}`, route => {
    if (route.request().method() === 'PUT') {
      writes.push(route.request().postDataJSON())
      return conflict(route)
    }
    return result(route, { ...open, ...owner, ...(writes.length && { termsVersion: 4, title: '改到南门' }) })
  })
  await page.goto(`/tasks/${uuid(1)}/edit`)
  const title = page.getByPlaceholder('任务标题')
  await title.fill('改到北门')
  await button(page, '核对修改').click()
  await button(page, '确认保存修改').click()
  await page.getByText(/改到南门 · 仍可编辑/).waitFor()
  assert.equal(await title.inputValue(), '改到北门')
  assert.ok(await button(page, '核对修改').isDisabled())
  assert.partialDeepStrictEqual(writes, [{ title: '改到北门', termsVersion: 3, rewardAmount: 10 }])
})

browserTest('直接接单遇到约定冲突，刷新后须重新确认新版本', async page => {
  const task: Task = { ...open }
  const writes: unknown[] = []
  await page.route(`**/api/v1/tasks/${uuid(1)}/accept`, route => {
    writes.push(route.request().postDataJSON())
    if (writes.length === 1) {
      task.termsVersion = 4
      task.title = '改为取两件'
      return conflict(route)
    }
    Object.assign(task, working)
    return result(route, task)
  })
  await detail(page, task)
  for (const title of [open.title, '改为取两件']) {
    await page.getByRole('heading', { name: title }).waitFor()
    await button(page, '直接接单').click()
    await button(page, '立即接单').click()
  }
  await button(page, '我已完成').waitFor()
  assert.deepEqual(writes, [{ termsVersion: 3 }, { termsVersion: 4 }])
})

browserTest('提交申请后按申请编号撤回，恢复重新申请入口', async page => {
  const task: Task = { ...open, matchingMode: 'APPLICATION' }
  const writes: unknown[] = []
  let application: Schema<'TaskApplicationView'> | undefined
  await page.route('**/api/v1/task-applications/mine/page?*', route =>
    result(route, { items: application ? [{ task, application }] : [] }))
  await page.route(`**/api/v1/tasks/${uuid(1)}/applications`, route => {
    writes.push(route.request().postDataJSON())
    application = {
      id: uuid(31), taskId: task.id, termsVersion: task.termsVersion, applicantId: uuid(2), status: 'PENDING',
      message: '我有空', createdAt: '2099-03-02T12:00:00', handledAt: null
    }
    return result(route, application)
  })
  await page.route(`**/api/v1/task-applications/${uuid(31)}`, route => {
    writes.push(route.request().method())
    assert.ok(application)
    application = { ...application, status: 'WITHDRAWN', handledAt: '2099-03-02T12:05:00' }
    return result(route, application)
  })
  await detail(page, task)
  await button(page, '申请接单').click()
  await button(page, '提交申请').click()
  await page.getByText('请输入 1～300 字申请留言').waitFor()
  await page.getByLabel('申请留言').fill('  我有空  ')
  await button(page, '提交申请').click()
  await button(page, '撤回申请').click()
  await button(page, '撤回').click()
  await button(page, '重新申请').waitFor()
  assert.deepEqual(writes, [{ termsVersion: 3, message: '我有空' }, 'DELETE'])
})

browserTest('选人时按留言核对接单人，提交申请编号与当前约定版本', async page => {
  const task: Task = { ...open, ...owner, matchingMode: 'APPLICATION', candidateCount: 2 }
  const writes: unknown[] = []
  await page.route(`**/api/v1/tasks/${uuid(1)}/applications`, route => result(route, [
    { applicantId: uuid(5), applicationId: uuid(30), nickname: '小张', message: '明天可以' },
    { applicantId: uuid(4), applicationId: uuid(31), nickname: '小林', message: '现在可以' }
  ]))
  await page.route(`**/api/v1/tasks/${uuid(1)}/applications/${uuid(31)}/accept`, route => {
    writes.push(route.request().postDataJSON())
    Object.assign(task, { status: 'IN_PROGRESS', providerId: uuid(4), providerName: '小林', cancellationAt: working.cancellationAt })
    return result(route, task)
  })
  await detail(page, task)
  await button(page.getByRole('article').filter({ hasText: '现在可以' }).filter({ hasNot: page.getByRole('article') }), '选定此人').click()
  await page.getByText(/选定 小林 后任务立即开始/).waitFor()
  assert.equal(await page.getByRole('link', { name: '编辑任务' }).count(), 0)
  await button(page, '选定并开始任务').click()
  await page.getByText('等待对方提交').waitFor()
  assert.deepEqual(writes, [{ termsVersion: 3 }])
})

browserTest('接单人上传交付凭证，失败后保留说明和图片，重试后进入待验收', async page => {
  const task: Task = { ...working }
  const attempts: FormData[] = []
  await page.route(`**/api/v1/tasks/${uuid(1)}/completion`, async route => {
    attempts.push(await formData(route.request()))
    if (attempts.length === 1) return route.fulfill({ status: 500, json: { code: 'INTERNAL_ERROR', message: '上传失败' } })
    Object.assign(task, { status: checking.status, submissions: checking.submissions, autoConfirmAt: checking.autoConfirmAt })
    return result(route, proof)
  })
  await detail(page, task)
  await button(page, '我已完成').click()
  const submit = button(page, '提交')
  assert.ok(await submit.isDisabled())
  const text = page.getByLabel('完成说明')
  await text.fill(proof.description)
  await page.locator('input[type=file]').setInputFiles({ name: 'receipt.png', mimeType: 'image/png', buffer: image })
  await submit.click()
  await page.getByText(/上传失败/).waitFor()
  assert.equal(await text.inputValue(), proof.description)
  await submit.click()
  await page.getByText(proof.description, { exact: true }).waitFor()
  assert.equal(await button(page, '确认验收').count(), 0)
  assert.equal(attempts.length, 2)
  for (const body of attempts) {
    const data = body.get('data')
    assert.ok(data instanceof File)
    assert.equal(data.type, 'application/json')
    assert.deepEqual(JSON.parse(await data.text()), { description: proof.description })
    const file = body.get('files')
    assert.ok(file instanceof File)
    assert.deepEqual(Buffer.from(await file.arrayBuffer()), image)
  }
})

browserTest('发布人退回当前凭证须填写原因，退回后等待补交', async page => {
  const task: Task = { ...checking }
  const writes: unknown[] = []
  await page.route(`**/api/v1/tasks/${uuid(1)}/completion/reject`, route => {
    writes.push(route.request().postDataJSON())
    task.status = 'IN_PROGRESS'
    task.cancellationAt = working.cancellationAt
    task.submissions = [{ attachments: [], proof: { ...proof, rejectedAt: '2099-03-04T16:00:00', rejectReason: '请补图' } }]
    return result(route, null)
  })
  await detail(page, task)
  await button(page, '退回修改').click()
  const submit = button(page, '确认退回')
  assert.ok(await submit.isDisabled())
  await page.getByLabel('退回原因').fill(' 请补图 ')
  await submit.click()
  await page.getByText('等对方补交').waitFor()
  await page.getByText('请补图', { exact: true }).waitFor()
  assert.equal(await button(page, '确认验收').count(), 0)
  assert.deepEqual(writes, [{ proofId: uuid(8), reason: '请补图' }])
})

browserTest('旧凭证验收冲突后重新核对，已退回两次时仍可确认新凭证并评价', async page => {
  const task: Task = { ...checking }
  const confirmations: unknown[] = []
  const reviews: Schema<'ReviewView'>[] = []
  await page.route(`**/api/v1/tasks/${uuid(1)}/completion/confirm`, route => {
    confirmations.push(route.request().postDataJSON())
    if (confirmations.length === 1) {
      task.submissions = [
        { attachments: [], proof: { ...proof, id: uuid(9), description: '补交的新凭证' } },
        { attachments: [], proof: { ...proof, rejectedAt: '2099-03-04T15:00:00' } },
        { attachments: [], proof: { ...proof, id: uuid(7), rejectedAt: '2099-03-04T13:00:00' } }
      ]
      return conflict(route)
    }
    task.status = 'COMPLETED'
    task.escrowStatus = 'SETTLED'
    return result(route, null)
  })
  await page.route(`**/api/v1/tasks/${uuid(1)}/reviews`, route => {
    if (route.request().method() === 'GET') return result(route, reviews)
    reviews.push({ reviewerId: uuid(2), ...route.request().postDataJSON() })
    return result(route, reviews[0])
  })
  await detail(page, task)
  for (const description of [proof.description, '补交的新凭证']) {
    await page.getByText(description, { exact: true }).waitFor()
    if (description !== proof.description) {
      assert.equal(await button(page, '退回修改').count(), 0)
      await button(page, '申请平台介入').waitFor()
      assert.deepEqual(confirmations, [{ proofId: uuid(8) }])
    }
    await button(page, '确认验收').click()
    const dialog = page.getByRole('dialog')
    await dialog.getByText(/10 积分将转给小林/).waitFor()
    await button(dialog, '确认验收').click()
    await dialog.waitFor({ state: 'hidden' })
  }
  await page.getByText('已向接单人支付 10 积分').waitFor()
  assert.deepEqual(confirmations, [{ proofId: uuid(8) }, { proofId: uuid(9) }])
  const rate = page.getByRole('slider')
  await rate.press('ArrowRight')
  await button(page, '提交评价').click()
  await page.getByText('请填写差评原因').waitFor()
  assert.deepEqual(reviews, [])
  await page.getByLabel('差评原因').fill(' 未按时送达 ')
  await button(page, '提交评价').click()
  await page.getByText('我给对方').waitFor()
  assert.equal(await button(page, '提交评价').count(), 0)
  assert.deepEqual(reviews, [{ reviewerId: uuid(2), rating: 1, comment: '未按时送达' }])
})

browserTest('接单人答复取消申请前仍能交付，同意后显示退款且不可评价', async page => {
  const pending: Schema<'NegotiationView'> = {
    id: uuid(45), status: 'PENDING', initiatorId: uuid(4), expiresAt: '2099-03-05T10:00:00', reason: '不需要了',
    createdAt: '2099-03-04T10:00:00', expiryReason: null, handledAt: null, handlerId: null, rejectionReason: null
  }
  const task: Task = { ...working, negotiations: [pending] }
  const writes: unknown[] = []
  await page.route(`**/api/v1/tasks/${uuid(1)}/negotiations/${uuid(45)}/decision`, route => {
    writes.push(route.request().postDataJSON())
    task.status = 'CANCELLED'
    task.cancellationReason = 'MUTUAL_RELEASE'
    task.escrowStatus = 'REFUNDED'
    task.negotiations = [{ ...pending, status: 'ACCEPTED', handlerId: uuid(2), handledAt: '2099-03-04T11:00:00' }]
    return result(route, null)
  })
  await detail(page, task)
  await button(page, '我已完成').waitFor()
  await button(page, '同意取消任务').click()
  await button(page, '确认取消任务').click()
  await page.getByText('10 积分已退回发布人', { exact: true }).waitFor()
  assert.equal(await button(page, '我已完成').count(), 0)
  assert.equal(await button(page, '提交评价').count(), 0)
  assert.deepEqual(writes, [{ action: 'ACCEPT' }])
})

browserTest('发布草稿用当前输入和原版本，冲突后加载新版本再删除', async page => {
  await page.clock.install({ time: new Date('2099-03-03T10:00:00+08:00') })
  const draft = { ...open, id: uuid(5), draftVersion: 6 }
  const writes: unknown[] = []
  await page.route(`**/api/v1/task-drafts/${uuid(5)}`, route => result(route, draft))
  await page.route(`**/api/v1/task-drafts/${uuid(5)}/publish?*`, route => {
    const request = route.request()
    writes.push([request.method(), new URL(request.url()).search, request.postDataJSON().title])
    draft.draftVersion++
    draft.title = '最新草稿'
    return conflict(route)
  })
  await page.route(`**/api/v1/task-drafts/${uuid(5)}?*`, route => {
    writes.push([route.request().method(), new URL(route.request().url()).search])
    return result(route, null)
  })
  await page.goto(`/drafts/${uuid(5)}`)
  const title = page.getByPlaceholder('任务标题')
  await title.fill('本次修改')
  await button(page, '核对并发布').click()
  await button(page, '确认发布任务').click()
  await page.getByRole('dialog', { name: '核对任务' }).waitFor({ state: 'hidden' })
  await button(page, '使用最新版本').click()
  assert.equal(await title.inputValue(), '本次修改')
  await button(page, '放弃本页修改并更新').click()
  await page.waitForFunction(() => document.querySelector<HTMLTextAreaElement>('textarea[placeholder=任务标题]')?.value === '最新草稿')
  await button(page, '更多草稿操作').click()
  await page.getByRole('menuitem', { name: '删除草稿' }).click()
  await button(page.getByRole('dialog'), '删除').click()
  await page.waitForURL(url => url.pathname === '/tasks/mine' && url.searchParams.get('tab') === 'drafts')
  assert.deepEqual(writes, [['POST', '?draftVersion=6', '本次修改'], ['DELETE', '?draftVersion=7']])
})

browserTest('发布人只能延长交付期限，保存后显示新的截止时间', async page => {
  await page.clock.install({ time: new Date('2099-03-03T10:00:00+08:00') })
  const task: Task = { ...working, ...owner, providerId: uuid(4), providerName: '小林' }
  const writes: unknown[] = []
  await page.route(`**/api/v1/tasks/${uuid(1)}/extend`, route => {
    writes.push(route.request().postDataJSON())
    task.deliveryDeadline = '2099-03-05T17:30:00'
    return result(route, task)
  })
  await detail(page, task)
  await button(page, '更多任务操作').click()
  await page.getByRole('menuitem', { name: '延长交付期限' }).click()
  const picker = page.getByLabel('新的截止时间（北京时间），必填')
  for (const time of ['11:30', '17:30']) {
    await picker.fill('2099/03/05 ' + time)
    await picker.press('Enter')
    await button(page, '确认延期').click()
    if (time === '11:30') await page.getByText(/交付截止须晚于/).waitFor()
  }
  await page.getByText(/17:30 前交付/).waitFor()
  assert.deepEqual(writes, [{ deliveryDeadline: task.deliveryDeadline }])
})

browserTest('争议补证仅填写说明时提交文字且不上传图片', async page => {
  await mockOpenDispute(page)
  const writes: unknown[] = []
  await page.route(`**/api/v1/disputes/${uuid(3)}/evidence`, route => {
    writes.push(route.request().postDataJSON())
    return result(route, null)
  })
  await page.goto(`/disputes/${uuid(3)}`)
  await button(page, '补充材料').click()
  const dialog = page.getByRole('dialog')
  await dialog.getByRole('textbox').fill('  已当面交接  ')
  await button(dialog, '提交材料').click()
  await dialog.waitFor({ state: 'hidden' })
  assert.deepEqual(writes, [{ note: '已当面交接' }])
})
