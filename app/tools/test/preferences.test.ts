import test from 'node:test'
import assert from 'node:assert/strict'
import { changedPreferences, preferenceForm, toggleChoice } from '../../entry/src/main/ets/agent/preferences'

test('校区和任务偏好按选中项保存，改变勾选顺序不会覆盖其他设备的修改', () => {
  const base = preferenceForm({ preferredCampuses: ['鼓楼', '仙林'], preferredTaskCategories: ['ERRAND'] })
  assert.deepEqual(changedPreferences(base, { ...base, campuses: ['仙林', '鼓楼'], style: ' 精简 ' }),
    { communicationStyle: '精简' })
  const categories = toggleChoice(base.categories, 'TUTORING')
  assert.deepEqual(changedPreferences(base, { ...base, categories }), { preferredTaskCategories: ['ERRAND', 'TUTORING'] })
  assert.deepEqual(toggleChoice(categories, 'ERRAND'), ['TUTORING'])
  assert.deepEqual(base.categories, ['ERRAND'])
})

test('清空字段发送 null，区分未指定和不限制宿舍信息', () => {
  const form = preferenceForm({ preferredCampuses: ['仙林'], preferredTaskCategories: ['ERRAND'],
    typicalAvailableWindows: ['周末'], rewardPreference: '积分支付', communicationStyle: '简短',
    privacyPreferences: { avoidPreciseDormInPublicText: false } })
  assert.equal(form.privacy, 2)
  assert.deepEqual(changedPreferences(form, preferenceForm()), {
    preferredCampuses: null, preferredTaskCategories: null, typicalAvailableWindows: null,
    rewardPreference: null, communicationStyle: null, privacyPreferences: null
  })
  assert.deepEqual(changedPreferences(form, { ...form, privacy: 1 }),
    { privacyPreferences: { avoidPreciseDormInPublicText: true } })
  assert.deepEqual(changedPreferences(preferenceForm(), preferenceForm()), {})
})
