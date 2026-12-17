import assert from 'node:assert/strict'
import { it } from 'node:test'
import { checkInCalendar } from '@/composables/presentation'

it('签到日历按北京时间跨年，包含今天和六天前，断签不清空记录', () => {
  const days = checkInCalendar(['2027-01-01', '2026-12-29', '2026-12-26'], Date.parse('2026-12-31T16:00:00Z'))
  assert.deepEqual(days.map(day => day.date), [
    '2026-12-26', '2026-12-27', '2026-12-28', '2026-12-29', '2026-12-30', '2026-12-31', '2027-01-01'
  ])
  assert.deepEqual(days.map(day => day.checked), [true, false, false, true, false, false, true])
})
