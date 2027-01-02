import { uuid } from '../uuid'
import assert from 'node:assert/strict'
import { browserTest, button, image, me, result, token } from './fixture'

const fullNickname = '江'.repeat(19) + '🌷'

for (const flow of ['注册', '重置密码', '修改密码']) {
  browserTest(`${flow}校验两次密码并仅提交对应凭据`, async page => {
    const password = 'Camp!26~'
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
      await page.goto('/account?tab=security&panel=password')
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
    if (register) {
      const nickname = page.getByRole('textbox', { name: '昵称' })
      await nickname.fill(fullNickname + '字')
      assert.equal(await nickname.inputValue(), fullNickname)
    }
    const fields = page.locator('input[autocomplete="new-password"]')
    const submit = page.getByRole('button', { name: action, exact: true })
    for (const invalid of ['Campus密码1', 'Campus 1']) {
      await fields.first().fill(invalid)
      await fields.last().fill(invalid)
      await submit.click()
      await page.locator('.password-field .el-form-item__error').waitFor()
      assert.equal(submitted, undefined)
    }
    await fields.first().fill(password)
    await fields.last().fill('Different123')
    await submit.click()
    await page.getByText('两次输入的密码不一致').waitFor()
    assert.equal(submitted, undefined)
    await fields.last().fill(password)
    await submit.click()
    if (editing) await page.waitForURL('**/account?tab=security')
    else await page.waitForURL('**/login')
    assert.deepEqual(submitted, editing ? { oldPassword: 'Previous123', newPassword: password }
      : register ? { email, password, registrationToken: 'test', nickname: fullNickname }
        : { email, newPassword: password, resetToken: 'test' })
  })
}

browserTest('资料昵称允许第 20 个字符为表情并限制超长输入', async page => {
  let profile = { ...me }
  await page.route('**/api/v1/users/me/profile', route => {
    if (route.request().method() === 'PUT') profile = { ...profile, ...route.request().postDataJSON() }
    return result(route, profile)
  })
  await page.goto('/account?tab=profile')
  const nickname = page.getByRole('textbox', { name: '昵称' })
  await nickname.fill(fullNickname + '字')
  assert.equal(await nickname.inputValue(), fullNickname)
  await page.getByRole('button', { name: '保存个人资料' }).click()
  await page.getByText('个人资料已保存').waitFor()
  assert.equal(profile.nickname, fullNickname)
})

browserTest('资料编辑和头像卡片共用一次查询，上传头像及跨页同步保留未保存的昵称', async page => {
  const context = page.context()
  let reads = 0
  let profile = { ...me, avatarUrl: '' }
  await context.route('**/api/v1/users/me/profile', route => {
    if (route.request().method() === 'PUT') profile = { ...profile, ...route.request().postDataJSON() }
    else reads++
    return result(route, profile)
  })
  await context.route('**/api/v1/users/me/avatar', route => {
    profile.avatarUrl = `/api/v1/users/${uuid(2)}/avatar`
    return result(route, { avatarUrl: profile.avatarUrl })
  })
  await context.route(`**/api/v1/users/${uuid(2)}/avatar`, route => route.fulfill({ body: image, contentType: 'image/png' }))
  await page.goto('/account?tab=profile')
  const nickname = page.getByRole('textbox', { name: '昵称' })
  await nickname.fill('还在编辑')
  await page.locator('input[type=file]').setInputFiles({ name: 'avatar.png', mimeType: 'image/png', buffer: image })
  await page.getByRole('button', { name: '确认更换头像' }).click()
  await page.locator('.avatar-link img').waitFor()
  assert.equal(await nickname.inputValue(), '还在编辑')
  assert.equal(reads, 1)

  const other = await context.newPage()
  await other.goto('/account?tab=profile')
  await other.getByRole('textbox', { name: '昵称' }).fill('小陈同学')
  await other.getByRole('button', { name: '保存个人资料' }).click()
  await other.getByLabel('我的个人主页').hover()
  await other.getByText('小陈同学', { exact: true }).waitFor()
  await page.bringToFront()
  await page.getByLabel('我的个人主页').hover()
  await page.getByText('小陈同学', { exact: true }).waitFor()
  assert.equal(await nickname.inputValue(), '还在编辑')
  // 两页各加载一次，保存前核对一次，收到变更的页面再读取一次。
  assert.equal(reads, 4)
  const save = page.getByRole('button', { name: '保存个人资料' })
  await save.click()
  await page.getByText('昵称已在别处修改。', { exact: false }).waitFor()
  await page.getByRole('button', { name: '继续编辑' }).click()
  assert.equal(profile.nickname, '小陈同学')
  assert.equal(await nickname.inputValue(), '还在编辑')
  await save.click()
  await page.getByRole('button', { name: '使用本页内容' }).click()
  await page.getByText('个人资料已保存').waitFor()
  assert.equal(profile.nickname, '还在编辑')
})

browserTest('两个标签页同时保存昵称和院系，后保存的一页不会覆盖另一项', async page => {
  const context = page.context()
  let profile = { ...me, college: '原院系' }
  let saves = 0
  await context.route('**/api/v1/users/me/profile', route => {
    if (route.request().method() === 'PUT') {
      saves++
      profile = { ...profile, ...route.request().postDataJSON() }
    }
    return result(route, profile)
  })
  await page.goto('/account?tab=profile')
  await page.getByRole('textbox', { name: '昵称' }).fill('陈月')
  const other = await context.newPage()
  await other.goto('/account?tab=profile')
  await other.getByRole('textbox', { name: '所属院系' }).fill('新院系')
  await Promise.all([page, other].map(async tab => {
    await tab.getByRole('button', { name: '保存个人资料' }).click()
    await tab.getByText('个人资料已保存').waitFor()
  }))
  assert.equal(saves, 2)
  assert.equal(profile.nickname, '陈月')
  assert.equal(profile.college, '新院系')
})

browserTest('在另一标签页取消招募后，积分页和头像卡片显示一致的余额', async page => {
  const context = page.context()
  let frozen = 10
  await context.route('**/api/v1/points', route => result(route, { balance: 80 - frozen, frozenBalance: frozen }))
  await context.route(`**/api/v1/tasks/${uuid(1)}`, route => result(route, {
    id: uuid(1), title: '帮忙搬桌子', category: 'ERRAND', requesterId: uuid(2), myRole: 'REQUESTER',
    rewardType: 'ONLINE', rewardAmount: 10, matchingMode: 'DIRECT_ACCEPT', deadline: '2099-03-05T12:00:00',
    escrowStatus: frozen ? 'FROZEN' : 'REFUNDED', status: frozen ? 'OPEN' : 'CANCELLED'
  }))
  await context.route(`**/api/v1/tasks/${uuid(1)}/cancel`, route => {
    frozen = 0
    return result(route, null)
  })
  let frozenRequests = 0
  await context.route('**/api/v1/users/me/frozen-tasks?*', route => {
    frozenRequests++
    return result(route, { items: [], total: 0 })
  })
  await page.goto('/account?tab=points&panel=frozen')
  const wallet = page.getByLabel('积分余额')
  await wallet.getByText('70', { exact: true }).waitFor()
  const other = await context.newPage()
  await other.goto(`/tasks/${uuid(1)}`)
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
  await page.goto('/account?tab=points')
  const wallet = page.getByLabel('积分余额')
  await wallet.getByText('80', { exact: true }).waitFor()
  await page.locator('.avatar-link').hover()
  await page.getByRole('button', { name: '签到领 5 积分' }).click()
  await wallet.getByText('85', { exact: true }).waitFor()
  assert.ok(await wallet.getByRole('button', { name: '今日已签到' }).isDisabled())
})

browserTest('游客登录遇限流时等待服务端指定时间，登录返回原页，退出后再访问须重新登录', async page => {
  await page.clock.install()
  const credentials = { email: 'demo@example.test', password: 'Test-pass7' }
  const writes: unknown[] = []
  await page.route('**/api/v1/auth/refresh', route => route.fulfill({ status: 401, json: { code: 'AUTHENTICATION_REQUIRED' } }))
  await page.route('**/api/v1/auth/login', route => {
    writes.push(route.request().postDataJSON())
    if (writes.length === 1) return route.fulfill({
      status: 429, headers: { 'Retry-After': '60' }, json: { code: 'RATE_LIMITED', message: '登录过于频繁' }
    })
    return result(route, { accessToken: token })
  })
  await page.route('**/api/v1/auth/logout', route => {
    writes.push(route.request().method())
    return result(route, null)
  })
  await page.goto('/account?tab=points&panel=frozen')
  await page.getByLabel('邮箱', { exact: true }).fill(credentials.email)
  await page.getByLabel('密码', { exact: true }).fill(credentials.password)
  await button(page, '登录').click()
  const retry = page.getByRole('button', { name: /秒后重试/ })
  await retry.waitFor()
  assert.ok(await retry.isDisabled())
  await page.clock.fastForward(61000)
  await button(page, '登录').click()
  await page.waitForURL('/account?tab=points&panel=frozen')
  await page.locator('.avatar-link').hover()
  await button(page, '退出登录').click()
  await page.waitForURL('/?tab=latest')
  await page.goto('/account?tab=points')
  await button(page, '登录').waitFor()
  assert.equal(new URL(page.url()).searchParams.get('redirect'), '/account?tab=points')
  assert.deepEqual(writes, [credentials, credentials, 'POST'])
})

for (const [path, purpose] of [['/register', 'register'], ['/reset-password', 'password']]) {
  browserTest((purpose === 'register' ? '注册' : '找回密码') + '发送验证码后按邮箱限制重发，更换地址时清除旧验证码', async page => {
    const sent: unknown[] = []
    await page.route('**/api/v1/auth/' + purpose + '/send-code', route => {
      sent.push(route.request().postDataJSON())
      return result(route, null)
    })
    await page.goto(path)
    const email = page.getByLabel('邮箱', { exact: true })
    const code = page.getByLabel('邮箱验证码')
    await email.fill('demo@example.test')
    await button(page, '发送验证码').click()
    const retry = page.getByRole('button', { name: /秒后重发/ })
    await retry.waitFor()
    await code.fill('123456')
    await email.fill('new@example.test')
    assert.equal(await code.inputValue(), '')
    assert.ok(await button(page, '发送验证码').isEnabled())
    await email.fill('DEMO@example.test')
    assert.ok(await retry.isDisabled())
    assert.deepEqual(sent, [{ email: 'demo@example.test' }])
  })
}

browserTest('更换登录邮箱先发送验证码，再提交新邮箱和六位验证码并刷新资料', async page => {
  let email = 'old@example.test'
  const writes: unknown[] = []
  await page.route('**/api/v1/users/me', route => result(route, { ...me, email }))
  await page.route('**/api/v1/account/email', route => {
    writes.push(route.request().postDataJSON())
    return result(route, null)
  })
  await page.route('**/api/v1/account/email/confirm', route => {
    writes.push(route.request().postDataJSON())
    email = 'new@example.test'
    return result(route, null)
  })
  await page.goto('/account?tab=security&panel=email')
  await page.getByLabel('新邮箱', { exact: true }).fill('new@example.test')
  await button(page, '发送验证码').click()
  await page.getByText('验证码已发送').waitFor()
  const code = page.getByLabel('新邮箱验证码')
  await code.fill('123')
  await button(page, '确认更换').click()
  await page.getByText('请输入六位验证码').waitFor()
  await code.fill('123456')
  await button(page, '确认更换').click()
  await page.getByText('new@example.test', { exact: true }).waitFor()
  assert.deepEqual(writes, [{ email }, { email, code: '123456' }])
})
