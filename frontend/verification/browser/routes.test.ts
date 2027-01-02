import assert from 'node:assert/strict'
import { uuid } from '../uuid'
import { browserTest, button } from './fixture'

browserTest('栏目入口补全默认 tab，保留筛选和锚点，其他用户的主页不展示私有栏目', async page => {
  await page.goto('/')
  await page.waitForURL('/?tab=latest')
  await page.goto('/?tab=people&q=%20#feed')
  await page.waitForURL(url => url.searchParams.get('tab') === 'latest' && url.hash === '#feed')
  await page.goto('/account?tab=unknown')
  await page.waitForURL('/account?tab=profile')
  await page.goto(`/users/${uuid(4)}?tab=marked`)
  await page.waitForURL(`/users/${uuid(4)}?tab=posts`)
  await page.goto(`/users/${uuid(2)}?tab=marked`)
  await page.getByRole('button', { name: '我的收藏', pressed: true }).waitFor()
})

browserTest('我的任务按栏目和参与记录切换，刷新与前进后退恢复同一视图', async page => {
  await page.goto('/tasks/mine')
  await page.waitForURL('/tasks/mine?tab=overview')
  await button(page, '我参与的').click()
  await page.waitForURL('/tasks/mine?tab=accepted')
  await button(page, '申请记录').click()
  await page.waitForURL('/tasks/mine?tab=accepted&panel=applications')
  await page.reload()
  await page.getByRole('button', { name: '申请记录', pressed: true }).waitFor()
  await page.goBack()
  await page.getByRole('button', { name: '接单记录', pressed: true }).waitFor()
  await page.goForward()
  await page.getByRole('button', { name: '申请记录', pressed: true }).waitFor()
})

browserTest('个人中心切换栏目清除二级面板，后退恢复账号安全面板', async page => {
  await page.goto('/account?tab=security&panel=password')
  const nav = page.getByRole('navigation', { name: '个人中心栏目' })
  await nav.getByRole('link', { name: '我的举报' }).click()
  await page.waitForURL('/account?tab=reports')
  await page.getByRole('heading', { name: '我的举报' }).waitFor()
  await page.goBack()
  await page.waitForURL('/account?tab=security&panel=password')
  await page.getByRole('heading', { name: '账号安全' }).waitFor()
})

browserTest('废弃的工作台入口进入未找到页面', async page => {
  await page.goto('/workspace/tasks')
  await page.getByText('找不到这个页面').waitFor()
  assert.equal(new URL(page.url()).pathname, '/workspace/tasks')
})
