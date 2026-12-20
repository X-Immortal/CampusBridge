import type { Schema } from '@/api/types'

const dateTime = new Intl.DateTimeFormat('zh-CN', {
  dateStyle: 'medium', timeStyle: 'short', timeZone: 'Asia/Shanghai', hour12: false,
})
const shortDateTime = new Intl.DateTimeFormat('zh-CN', {
  month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', timeZone: 'Asia/Shanghai', hour12: false,
})
const percent = new Intl.NumberFormat('zh-CN', { style: 'percent', maximumFractionDigits: 1 })

export function campusTimestamp(value?: string | null) {
  if (!value) return NaN
  const hasOffset = /(?:Z|[+-]\d{2}:\d{2})$/i.test(value)
  return Date.parse(hasOffset ? value : `${value}+08:00`)
}

export function formatDateTime(value?: string | null) {
  const instant = campusTimestamp(value)
  return Number.isNaN(instant) ? '—' : dateTime.format(instant)
}

export function formatShortDateTime(value?: string | null) {
  const instant = campusTimestamp(value)
  return Number.isNaN(instant) ? '—' : shortDateTime.format(instant)
}

export function formatRecordTime(value?: string | null, now = Date.now()) {
  const instant = campusTimestamp(value)
  if (Number.isNaN(instant)) return '—'
  const year = dayStamp.format(instant).slice(0, 4)
  return (dayStamp.format(now).startsWith(year) ? '' : year + '/') + shortDateTime.format(instant)
}

const dayFormat = new Intl.DateTimeFormat('zh-CN', { timeZone: 'Asia/Shanghai', dateStyle: 'long' })
const weekday = new Intl.DateTimeFormat('zh-CN', { weekday: 'long', timeZone: 'Asia/Shanghai' })
const dayMs = 86_400_000

export function noticeTime(value?: string) {
  const time = campusTimestamp(value)
  return Number.isNaN(time) ? '—' : dayLabel(time, Date.now(), 'notice') + ' ' + clock.format(time)
}

function dayLabel(time: number, now: number, usage: 'notice' | 'chat') {
  const day = dayFormat.format(time)
  const today = dayFormat.format(now)
  if (day === today) return usage === 'chat' ? '' : '今天'
  if (day === dayFormat.format(now - dayMs)) return '昨天'
  const weekAgo = now - 7 * dayMs
  if (usage === 'chat' && time > weekAgo && time < now && day !== dayFormat.format(weekAgo)) {
    return weekday.format(time)
  }
  return day.startsWith(today.split('年')[0] + '年') ? day.split('年')[1] : day
}

export function formatRelativeTime(value?: string | null) {
  const instant = campusTimestamp(value)
  if (Number.isNaN(instant)) return '—'
  const diffSec = Math.floor((Date.now() - instant) / 1000)
  if (diffSec < 60) return '刚刚'
  const diffMin = Math.floor(diffSec / 60)
  if (diffMin < 60) return `${diffMin} 分钟前`
  const diffHour = Math.floor(diffMin / 60)
  if (diffHour < 24) return `${diffHour} 小时前`
  const diffDay = Math.floor(diffHour / 24)
  if (diffDay < 7) return `${diffDay} 天前`
  return shortDateTime.format(instant)
}

export function notificationTitle({ type, title, subjectTitle }: Schema<'NotificationView'>) {
  switch (type) {
    case 'CONFIRMATION_TIMEOUT_COMPLETED': return subjectTitle ? `《${subjectTitle}》已自动验收` : title
    case 'CONFIRMATION_TIMEOUT_REMINDER': return '请及时验收。提交满 48 小时后，系统会自动验收'
    case 'NEGOTIATION_EXPIRED': return '取消申请已失效'
    // 旧提醒只在标题中保存了当时的截止时间。
    case 'DELIVERY_REMINDER': return title?.replace(/前提交凭证$/, '前提交完成说明')
    case 'DELIVERY_OVERDUE': return title?.replace(/^交付已逾期，未提交将在 /, '任务已逾期。若仍未提交，任务将在 ')
    default: return title
  }
}

export function formatDeadlineStatus(value?: string | null, now = Date.now(), prefix = '') {
  const instant = campusTimestamp(value)
  if (Number.isNaN(instant)) return { text: '—', urgent: false, expired: false }
  const diffMs = instant - now
  if (diffMs <= 0) return { text: prefix + '已截止', urgent: false, expired: true }
  const diffMin = Math.ceil(diffMs / 60_000)
  if (diffMin < 60) return { text: `${prefix}还剩 ${diffMin} 分钟`, urgent: true, expired: false }
  const diffHour = Math.floor(diffMin / 60)
  if (diffHour < 24) return { text: `${prefix}还剩 ${diffHour} 小时`, urgent: diffHour <= 6, expired: false }
  const diffDay = Math.floor(diffHour / 24)
  if (diffDay <= 7) return { text: `${prefix}还剩 ${diffDay} 天`, urgent: false, expired: false }
  return { text: `${shortDateTime.format(instant)} ${prefix}截止`, urgent: false, expired: false }
}

const clock = new Intl.DateTimeFormat('zh-CN', {
  hour: '2-digit', minute: '2-digit', timeZone: 'Asia/Shanghai', hour12: false,
})
const dayStamp = new Intl.DateTimeFormat('en-CA', {
  year: 'numeric', month: '2-digit', day: '2-digit', timeZone: 'Asia/Shanghai',
})
export function checkInCalendar(dates: readonly string[] = [], today = Date.now()) {
  const checked = new Set(dates)
  return Array.from({ length: 7 }, (_, index) => {
    const date = dayStamp.format(today - (6 - index) * dayMs)
    return { date, checked: checked.has(date) }
  })
}

const monthDay = new Intl.DateTimeFormat('zh-CN', {
  month: 'numeric', day: 'numeric', timeZone: 'Asia/Shanghai',
})

const chatGapMs = 5 * 60_000

export function chatTimeDivider(value?: string, previousValue?: string, now = Date.now()) {
  const instant = campusTimestamp(value)
  if (Number.isNaN(instant)) return
  const previous = campusTimestamp(previousValue)
  const day = dayStamp.format(instant)
  const sameDay = Number.isFinite(previous) && day === dayStamp.format(previous)
  if (sameDay && instant - previous < chatGapMs) return

  const time = clock.format(instant)
  const label = dayLabel(instant, now, 'chat')
  return label ? `${label} ${time}` : time
}

/** 截止时刻：近两天说“今天/明天 + 时分”，更远说“月日 + 时分”。 */
export function formatDeadlineMoment(value?: string | null) {
  const instant = campusTimestamp(value)
  if (Number.isNaN(instant)) return '—'
  const now = Date.now()
  const target = dayStamp.format(instant)
  const time = clock.format(instant)
  if (target === dayStamp.format(now)) return `今天 ${time}`
  if (target === dayStamp.format(now + 86_400_000)) return `明天 ${time}`
  return `${monthDay.format(instant)} ${time}`
}

export function formatPercent(value?: number | null) {
  return value == null ? '—' : percent.format(value)
}
