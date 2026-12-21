import assert from 'node:assert/strict'
import { browserTest, me, result } from './fixture'

for (const flow of ['注册', '重置密码', '修改密码']) {
  browserTest(`${flow}校验两次密码并仅提交对应凭据`, async page => {
    const password = 'Campus2026'
    const email = 'student@example.test'
    const register = flow === '注册'
    const editing = flow === '修改密码'
    const endpoint = register ? 'register' : 'password'
    const action = editing ? '确认修改' : flow
    let submitted: unknown
    await page.route(editing ? '**/api/v1/account/password' : `**/api/v1/auth/${endpoint}/confirm`, route => {
      submitted = route.request().postDataJSON()
      return result(route, null)
    })
    if (editing) {
      await page.goto('/workspace/profile?section=password')
      await page.getByLabel('当前密码', { exact: true }).fill('Previous123')
    } else {
      await page.route(`**/api/v1/auth/${endpoint}/verify-code`, route =>
        result(route, register ? { registrationToken: 'test' } : { resetToken: 'test' }))
      await page.goto(register ? '/register' : '/reset-password')
      assert.equal(await page.locator('input[type=password]').count(), 0)
      await page.getByLabel('邮箱', { exact: true }).fill(email)
      await page.getByLabel('邮箱验证码').fill('123456')
      await page.getByRole('button', { name: '下一步' }).click()
      await page.locator('input[autocomplete="new-password"]:focus').waitFor()
    }
    const fields = page.locator('input[autocomplete="new-password"]')
    const submit = page.getByRole('button', { name: action, exact: true })
    await fields.first().fill(password)
    await fields.last().fill('Different123')
    await submit.click()
    await page.getByText('两次输入的密码不一致').waitFor()
    assert.equal(submitted, undefined)
    await fields.last().fill(password)
    await submit.click()
    if (editing) await page.waitForURL('**/workspace/profile?section=security')
    else await page.waitForURL('**/auth')
    assert.deepEqual(submitted, editing ? { oldPassword: 'Previous123', newPassword: password }
      : register ? { email, password, registrationToken: 'test' } : { email, newPassword: password, resetToken: 'test' })
  })
}

browserTest('资料编辑和头像卡片共用一次查询，上传头像及跨页同步保留未保存的昵称', async page => {
  const context = page.context()
  let reads = 0
  let profile = { ...me, avatarUrl: '' }
  await context.route('**/api/v1/users/me/profile', route => {
    if (route.request().method() === 'PUT') profile = { ...profile, ...route.request().postDataJSON() }
    else reads++
    return result(route, profile)
  })
  const image = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+yWhsAAAAASUVORK5CYII=', 'base64')
  await context.route('**/api/v1/users/me/avatar', route => {
    profile.avatarUrl = '/api/v1/users/2/avatar'
    return result(route, { avatarUrl: profile.avatarUrl })
  })
  await context.route('**/api/v1/users/2/avatar', route => route.fulfill({ body: image, contentType: 'image/png' }))
  await page.goto('/workspace/profile')
  const nickname = page.getByRole('textbox', { name: '昵称' })
  await nickname.fill('还在编辑')
  await page.locator('input[type=file]').setInputFiles({ name: 'avatar.png', mimeType: 'image/png', buffer: image })
  await page.getByRole('button', { name: '确认更换头像' }).click()
  await page.locator('.avatar-link img').waitFor()
  assert.equal(await nickname.inputValue(), '还在编辑')
  assert.equal(reads, 1)

  const other = await context.newPage()
  await other.goto('/workspace/profile')
  await other.getByRole('textbox', { name: '昵称' }).fill('小陈同学')
  await other.getByRole('button', { name: '保存个人资料' }).click()
  await other.getByLabel('我的个人主页').hover()
  await other.getByText('小陈同学', { exact: true }).waitFor()
  await page.bringToFront()
  await page.getByLabel('我的个人主页').hover()
  await page.getByText('小陈同学', { exact: true }).waitFor()
  assert.equal(await nickname.inputValue(), '还在编辑')
  assert.equal(reads, 3)
})

browserTest('在另一标签页取消招募后，积分页和头像卡片显示一致的余额', async page => {
  const context = page.context()
  let frozen = 10
  await context.route('**/api/v1/points', route => result(route, { balance: 80 - frozen, frozenBalance: frozen }))
  await context.route('**/api/v1/tasks/1', route => result(route, {
    id: 1, title: '帮忙搬桌子', category: 'ERRAND', requesterId: 2, myRole: 'REQUESTER',
    rewardType: 'ONLINE', rewardAmount: 10, matchingMode: 'DIRECT_ACCEPT', deadline: '2099-03-05T12:00:00',
    escrowStatus: frozen ? 'FROZEN' : 'REFUNDED', status: frozen ? 'OPEN' : 'CANCELLED'
  }))
  await context.route('**/api/v1/tasks/1/cancel', route => {
    frozen = 0
    return result(route, null)
  })
  let frozenRequests = 0
  await context.route('**/api/v1/users/me/frozen-tasks?*', route => {
    frozenRequests++
    return result(route, { items: [], total: 0 })
  })
  await page.goto('/workspace/points?panel=frozen')
  const wallet = page.getByLabel('积分余额')
  await wallet.getByText('70', { exact: true }).waitFor()
  const other = await context.newPage()
  await other.goto('/tasks/1')
  await other.getByLabel('更多任务操作').first().click()
  await other.getByText('取消招募', { exact: true }).first().click()
  await other.getByRole('button', { name: '取消招募', exact: true }).last().click()
  await other.getByText('已取消', { exact: false }).first().waitFor()
  await page.bringToFront()
  await wallet.getByText('80', { exact: true }).waitFor()
  await page.locator('.avatar-link').hover()
  await page.locator('.personal-panel').getByText('80', { exact: true }).waitFor()
  assert.deepEqual(await wallet.locator('strong').allTextContents(), ['80', '0'])
  assert.equal(frozenRequests, 2)
})

browserTest('头像卡片签到后，当前积分页同时更新余额和签到按钮', async page => {
  await page.route('**/api/v1/points/check-ins', route =>
    result(route, { balance: 85, frozenBalance: 0, checkedInToday: true }))
  await page.goto('/workspace/points')
  const wallet = page.getByLabel('积分余额')
  await wallet.getByText('80', { exact: true }).waitFor()
  await page.locator('.avatar-link').hover()
  await page.getByRole('button', { name: '签到领 5 积分' }).click()
  await wallet.getByText('85', { exact: true }).waitFor()
  assert.ok(await wallet.getByRole('button', { name: '今日已签到' }).isDisabled())
})
