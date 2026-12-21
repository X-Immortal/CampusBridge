import assert from 'node:assert/strict'
import type { Page } from 'playwright'
import { browserTest, me, mockOpenDispute, result } from './fixture'

async function signInAdmin(page: Page) {
  const accessToken = 'test.' + btoa(JSON.stringify({ sub: '9', sid: 'admin', role: 'ADMIN' })) + '.test'
  await page.route('**/api/v1/auth/refresh', route => result(route, { accessToken }))
  await page.route('**/api/v1/admin/dashboard/todos', route => result(route, []))
}

browserTest('用户封禁只在限时封禁时提交天数，再次打开恢复默认值', async page => {
  await signInAdmin(page)
  await page.route('**/api/v1/admin/users?*', route => result(route, { items: [{ ...me, enabled: true }], total: 1 }))
  const payloads: unknown[] = []
  await page.route('**/api/v1/admin/users/2/disable', route => {
    payloads.push(route.request().postDataJSON())
    return result(route, null)
  })
  await page.goto('/admin/users')
  const open = page.getByRole('button', { name: '封禁', exact: true })
  const dialog = page.getByRole('dialog', { name: /封禁用户/ })
  await open.click()
  await dialog.getByText('永久封禁', { exact: true }).click()
  await dialog.getByRole('button', { name: '永久封禁该用户' }).click()
  await dialog.waitFor({ state: 'hidden' })
  await open.click()
  await dialog.getByRole('button', { name: '封禁 7 天' }).click()
  await dialog.waitFor({ state: 'hidden' })
  assert.deepEqual(payloads, [{}, { days: 7 }])
})

browserTest('举报列表只请求当前视图，返回时刷新原页，切换视图后回到第一页', async page => {
  await signInAdmin(page)
  const queries: string[] = []
  const report = { id: 7, targetType: 'POST', targetId: 10, status: 'PENDING', reason: '重复信息' }
  await page.route('**/api/v1/admin/reports/7', route => result(route, report))
  await page.route('**/api/v1/admin/reports/targets?*', route => {
    const params = new URL(route.request().url()).searchParams
    queries.push(`对象/${params.get('page')}`)
    const group = { targetType: 'POST', targetId: 10, reportCount: 1, latestReportId: 7, targetSummary: '帖子摘要' }
    return result(route, { items: [group], total: 1, size: 20 })
  })
  await page.route('**/api/v1/admin/reports?*', route => {
    const params = new URL(route.request().url()).searchParams
    queries.push(`工单/${params.get('page')}`)
    return result(route, { items: [{ ...report, reason: `工单内容 ${queries.length}` }], total: 23, size: 20 })
  })
  await page.goto('/admin/reports')
  await page.getByText('帖子摘要').waitFor()
  assert.deepEqual(queries, ['对象/1'])
  await page.getByText('全部工单', { exact: true }).click()
  await page.getByText('工单内容 2').waitFor()
  await page.locator('.el-pager').getByText('2', { exact: true }).click()
  await page.getByText('工单内容 3').waitFor()
  await page.getByRole('link', { name: '处理工单' }).click()
  await page.getByRole('heading', { name: '举报工单 #7' }).waitFor()
  await page.goBack()
  await page.getByText('工单内容 4').waitFor()
  await page.setViewportSize({ width: 390, height: 780 })
  await page.getByText('按举报对象', { exact: true }).click()
  await page.getByText('帖子摘要').waitFor()
  assert.deepEqual(queries, ['对象/1', '工单/1', '工单/2', '工单/2', '对象/1'])
})

browserTest('审核状态可用方向键切换，选择全部状态清除查询条件，每次切换只请求一次', async page => {
  await signInAdmin(page)
  const statuses: (string | null)[] = []
  await page.route('**/api/v1/admin/content-reviews?*', route => {
    const status = new URL(route.request().url()).searchParams.get('status')
    statuses.push(status)
    return result(route, { items: [], total: statuses.length })
  })
  await page.goto('/admin/content-reviews')
  const filter = page.getByRole('radiogroup', { name: '工单状态' })
  const pending = filter.getByRole('radio', { name: '待审核' })
  await pending.focus()
  assert.equal(await pending.isChecked(), true)
  await pending.press('ArrowRight')
  await page.getByText('共 2 条').waitFor()
  assert.equal(await filter.getByRole('radio', { name: '已通过' }).isChecked(), true)
  await filter.getByText('全部状态').click()
  await page.getByText('共 3 条').waitFor()
  assert.equal(await filter.getByRole('radio', { name: '全部状态' }).isChecked(), true)
  await filter.getByText('已驳回').click()
  await page.getByText('共 4 条').waitFor()
  await filter.getByText('已驳回').click()
  await page.getByText('共 5 条').waitFor()
  assert.deepEqual(statuses, ['PENDING', 'APPROVED', null, 'REJECTED', 'REJECTED'])
})

browserTest('运营看板的时间预设与自定义天数保持同步', async page => {
  await signInAdmin(page)
  await page.route('**/api/v1/admin/dashboard/{task-status,report-status,report-target-type}', route => result(route, []))
  await page.route('**/api/v1/admin/dashboard/trends?*', route => result(route, { days: [] }))
  await page.goto('/admin')
  const presets = page.getByRole('radiogroup', { name: '趋势时间范围' })
  const input = page.getByRole('spinbutton', { name: '自定义天数' })
  await presets.getByRole('radio', { name: '近 7 天' }).press('ArrowRight')
  assert.equal(await input.inputValue(), '14')
  await input.fill('9')
  await input.press('Enter')
  await input.blur()
  assert.equal(await presets.getByRole('radio', { checked: true }).count(), 0)
  await presets.getByText('近 30 天').click()
  assert.equal(await input.inputValue(), '30')
})

browserTest('实名审核只提交确认的关键词，切换状态保留搜索条件，清空后移除关键词', async page => {
  await signInAdmin(page)
  const endpoint = '**/api/v1/admin/verifications?*'
  const queries: [string | null, string | null, string | null][] = []
  await page.route(endpoint, route => {
    const params = new URL(route.request().url()).searchParams
    queries.push([params.get('keyword'), params.get('status'), params.get('page')])
    return result(route, { items: [], total: 0 })
  })
  await Promise.all([page.waitForResponse(endpoint), page.goto('/admin/verifications')])
  const field = page.getByRole('textbox', { name: '搜索昵称、学校或院系' })
  await field.fill('  小林  ')
  await Promise.all([page.waitForResponse(endpoint), field.press('Enter')])
  await field.fill('未提交')
  const statuses = page.getByRole('radiogroup', { name: '实名状态筛选' })
  await Promise.all([page.waitForResponse(endpoint), statuses.getByText('全部记录').click()])
  await field.hover()
  await Promise.all([page.waitForResponse(endpoint), page.getByRole('search').locator('.el-input__clear').click()])
  assert.deepEqual(queries, [
    [null, 'PENDING', '1'], ['小林', 'PENDING', '1'], ['小林', null, '1'], [null, null, '1']
  ])
})

browserTest('合并处分携带原举报范围，取消封禁后不再提交天数', async page => {
  await signInAdmin(page)
  const scope = { latestReportId: 8, reportCount: 2 }
  await page.route('**/api/v1/admin/reports/7', route => result(route, {
    id: 7, targetType: 'POST', targetId: 10, targetOwnerId: 4, status: 'PENDING', scope
  }))
  let submitted: unknown
  await page.route('**/api/v1/admin/reports/7/punish', route => {
    submitted = route.request().postDataJSON()
    return result(route, null)
  })
  await page.goto('/admin/reports/7')
  await page.getByRole('button', { name: '合并处分' }).click()
  const dialog = page.getByRole('dialog', { name: '合并处分' })
  await dialog.getByText('一般', { exact: true }).click()
  await page.getByRole('option', { name: '严重' }).click()
  const ban = dialog.getByText(/同时封禁责任账号/)
  await ban.click()
  const days = dialog.getByRole('spinbutton')
  await days.fill('14')
  await days.blur()
  await dialog.getByRole('button', { name: '处分并封禁 14 天' }).waitFor()
  await ban.click()
  await dialog.getByRole('textbox').fill('  重复发布违规广告  ')
  await dialog.getByRole('button', { name: '确认合并处分' }).click()
  await dialog.waitFor({ state: 'hidden' })
  assert.deepEqual(submitted, { scope, severity: 'SEVERE', decisionNote: '重复发布违规广告', disableAccount: false })
})

browserTest('裁决时发现新材料，保留说明并按最新材料重新选择结论', async page => {
  await signInAdmin(page)
  const detail = await mockOpenDispute(page)
  const submissions: unknown[] = []
  await page.route('**/api/v1/admin/disputes/3/ruling', route => {
    submissions.push(route.request().postDataJSON())
    if (submissions.length === 1) {
      detail.latestEvidenceId = 5
      return route.fulfill({ status: 409, json: { code: 'RESOURCE_CONFLICT', message: '有新的补充材料' } })
    }
    return result(route, null)
  })
  await page.goto('/admin/disputes/3')
  const open = page.getByRole('button', { name: '提交裁决' })
  const dialog = page.getByRole('dialog', { name: '处理任务争议' })
  const explanation = dialog.getByRole('textbox')
  const note = '双方均已确认完成搬运'
  for (const attempt of [1, 2]) {
    await open.click()
    await dialog.getByText('请选择', { exact: true }).click()
    await page.getByRole('option', { name: '认定接单人已完成任务' }).click()
    if (attempt === 1) await explanation.fill(note)
    else assert.equal(await explanation.inputValue(), note)
    await dialog.getByRole('button', { name: '提交最终裁决' }).click()
    await dialog.waitFor({ state: 'hidden' })
  }
  assert.deepEqual(submissions, [4, 5].map(latestEvidenceId => ({ ruling: 'FAVOR_PROVIDER', note, latestEvidenceId })))
})
