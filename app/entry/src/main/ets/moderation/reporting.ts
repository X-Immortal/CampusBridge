import type { CreateReport, CreateReportTargetTypeEnum, MyReport, ReportDecisionView } from '../business/api'

export const reasons = ['广告引流 / 联系方式违规', '虚假或误导信息', '言语骚扰 / 人身攻击', '其他']
export const statuses = ['PENDING', 'PUNISHED', 'DISMISSED'] as const

const targets = { TASK: '任务', POST: '帖子', REPLY: '评论', USER: '用户', MESSAGE: '私信' }
const labels = { PENDING: '待处理', PUNISHED: '举报成立', DISMISSED: '举报未成立' }

export function targetName(type?: CreateReportTargetTypeEnum): string {
  return type ? targets[type] : '内容'
}

export function statusLabel(status?: MyReport['status']): string {
  return status ? labels[status] : ''
}

export function report(targetType: CreateReportTargetTypeEnum, targetId: number, choice: number,
  custom: string, details: string): CreateReport | string {
  if (!targetId) return '没有找到举报对象'
  if (!reasons[choice]) return '请选择举报原因'
  const reason = choice === reasons.length - 1 ? custom.trim() : reasons[choice]!
  if (!reason || reason.length > 100) return '请填写举报原因，最多 100 字'
  const description = details.trim()
  if (!description || description.length > 1000) return '请填写具体情况，最多 1000 字'
  return { targetType, targetId, reason, description }
}

export function source(row: MyReport): string {
  if (!row.targetId) return ''
  if (row.targetType === 'POST' && row.status !== 'PUNISHED') return '查看原帖'
  if (row.targetType === 'TASK') return '查看任务'
  if (row.targetType === 'USER') return '查看主页'
  return ''
}

export function verdict(result: ReportDecisionView, user: number): string {
  const affected = result.targetUserId === user
  const severity = result.severity === 'SEVERE' ? '严重违规' : result.severity === 'MODERATE' ? '一般违规' : ''
  return [severity, result.accountDisabled && (affected ? '你的账号已被封禁' : '被举报的账号已被封禁'),
    result.decisionNote].filter(Boolean).join(' · ')
}
