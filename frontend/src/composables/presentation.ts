const dateTime = new Intl.DateTimeFormat('zh-CN', {
  dateStyle: 'medium', timeStyle: 'short', timeZone: 'Asia/Shanghai', hour12: false
})
const percent = new Intl.NumberFormat('zh-CN', { style: 'percent', maximumFractionDigits: 1 })

export function formatDateTime(value?: string | null) {
  if (!value) return '—'
  const hasOffset = /(?:Z|[+-]\d{2}:\d{2})$/i.test(value)
  const date = new Date(hasOffset ? value : `${value}+08:00`)
  return Number.isNaN(date.getTime()) ? '—' : dateTime.format(date)
}

export function formatPercent(value?: number | null) {
  return value == null ? '—' : percent.format(value)
}
