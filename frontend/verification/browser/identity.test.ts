import { uuid } from '../uuid'
import assert from 'node:assert/strict'
import { browserTest, button, conflict, formData, image, result, token } from './fixture'

browserTest('未实名用户从发布页提交材料，撤回遇审核通过时更新资格并返回发布页', async page => {
  const unverified = 'test.' + btoa(JSON.stringify({ sub: uuid(2), sid: 'test', role: 'USER', verified: false })) + '.test'
  const applicant = { realName: '测试同学', school: '测试大学', studentNumber: '12345678', department: '测试学院' }
  let status: 'PENDING' | 'VERIFIED' | undefined
  const submissions: FormData[] = []
  const withdrawals: string[] = []
  const sessions: boolean[] = []
  await page.route('**/api/v1/auth/refresh', route => {
    sessions.push(status === 'VERIFIED')
    return result(route, { accessToken: status === 'VERIFIED' ? token : unverified })
  })
  await page.route('**/api/v1/verifications', async route => {
    if (route.request().method() === 'POST') {
      submissions.push(await formData(route.request()))
      status = 'PENDING'
    }
    return status ? result(route, { ...applicant, id: uuid(47), status })
      : route.fulfill({ status: 404, json: { code: 'VERIFICATION_NOT_FOUND' } })
  })
  await page.route('**/api/v1/verifications/current?*', route => {
    withdrawals.push(route.request().method() + new URL(route.request().url()).search)
    status = 'VERIFIED'
    return conflict(route)
  })
  await page.goto('/tasks/new')
  await page.getByRole('link', { name: '去实名' }).click()
  await page.getByLabel('真实姓名').fill(applicant.realName)
  await page.getByLabel('学号').fill(applicant.studentNumber)
  await page.getByLabel('学校').fill(applicant.school)
  await page.getByLabel('院系').fill(applicant.department)
  const submit = button(page, '提交认证申请')
  assert.ok(await submit.isDisabled())
  await page.locator('input[type=file]').setInputFiles({ name: 'card.png', mimeType: 'image/png', buffer: image })
  await submit.click()
  await button(page, '撤回申请').click()
  await button(page, '确认撤回').click()
  await page.waitForURL('/tasks/new')
  await page.getByPlaceholder('任务标题').waitFor()
  assert.equal(submissions.length, 1)
  const data = submissions[0].get('data')
  const file = submissions[0].get('file')
  assert.ok(data instanceof File && file instanceof File)
  assert.deepEqual(JSON.parse(await data.text()), applicant)
  assert.deepEqual(Buffer.from(await file.arrayBuffer()), image)
  assert.deepEqual(withdrawals, [`DELETE?verificationId=${uuid(47)}`])
  assert.deepEqual(sessions, [false, true])
})

browserTest('撤回冲突后展示新申请，再次确认时只撤回最新编号', async page => {
  const writes: string[] = []
  await page.route('**/api/v1/verifications', route => result(route, writes.length < 2 ? {
    id: uuid(writes.length ? 51 : 47), status: 'PENDING', school: writes.length ? '新学校' : '原学校', studentNumber: '12345678'
  } : null))
  await page.route('**/api/v1/verifications/current?*', route => {
    writes.push(new URL(route.request().url()).search)
    return writes.length === 1 ? conflict(route) : result(route, null)
  })
  await page.goto('/workspace/profile?section=verification')
  for (const school of ['原学校', '新学校']) {
    await page.getByRole('heading', { name: school }).waitFor()
    await button(page, '撤回申请').click()
    const dialog = page.getByRole('dialog', { name: '撤回实名申请' })
    await dialog.getByText(new RegExp(school)).waitFor()
    await button(dialog, '确认撤回').click()
    await dialog.waitFor({ state: 'hidden' })
  }
  await button(page, '提交认证申请').waitFor()
  assert.deepEqual(writes, [`?verificationId=${uuid(47)}`, `?verificationId=${uuid(51)}`])
})
