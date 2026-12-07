const dateTime = new Intl.DateTimeFormat('zh-CN', {
  dateStyle: 'medium', timeStyle: 'short', timeZone: 'Asia/Shanghai', hour12: false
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

export function formatPercent(value?: number | null) {
  return value == null ? '—' : percent.format(value)
}
