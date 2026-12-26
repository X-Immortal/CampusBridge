import type { CreateTaskRequest, EditTaskRequest, SaveTaskDraftRequest, TaskDetailView, TaskDraftView } from '../business/api'
import { campuses, categories, rewardTypes, timestamp } from '../business/format'

export interface Fields {
  title?: string
  description?: string
  campus?: string
  category?: string
  matchingMode?: string
  location?: string
  deliveryLocation?: string
  deadline?: string
  deliveryDeadline?: string
  rewardType?: string
  rewardAmount?: string
  rewardDescription?: string
  completionStandard?: string
  requiresProof?: boolean
  routeHint?: string
}

export function editable(task: TaskDetailView, now = Date.now()): boolean {
  return task.myRole === 'REQUESTER' && task.status === 'OPEN' && task.candidateCount === 0 &&
    timestamp(task.deadline) > now && !!task.termsVersion
}

export function descriptionHint(category?: string): string {
  switch (category) {
    case 'ERRAND': return '取送物品、数量和时间…'
    case 'AGENCY': return '代办事项、材料和回执要求…'
    case 'TUTORING': return '学习主题、难点和时间…'
    default: return '具体要做什么，有哪些注意事项？'
  }
}

export function fromTask(task: TaskDraftView | TaskDetailView, repost = false): Fields {
  return {
    title: task.title ?? '', description: task.description ?? '', category: task.category ?? '',
    campus: task.campus ?? '', matchingMode: task.matchingMode ?? defaultMode(task.category),
    location: task.location ?? '', deliveryLocation: task.deliveryLocation ?? '',
    deadline: repost ? '' : task.deadline ?? '', deliveryDeadline: repost ? '' : task.deliveryDeadline ?? '',
    rewardType: task.rewardType ?? '', rewardAmount: task.rewardAmount?.toString() ?? '',
    rewardDescription: task.rewardDescription ?? '', completionStandard: task.completionStandard ?? '',
    requiresProof: task.requiresProof ?? false, routeHint: task.routeHint ?? ''
  }
}

function defaultMode(category?: string): SaveTaskDraftRequest['matchingMode'] {
  if (category) return category === 'ERRAND' ? 'DIRECT_ACCEPT' : 'APPLICATION'
}

export function update(form: Fields, changes: Fields): Fields {
  const values = { ...form, ...changes }
  if (changes.category && form.category !== changes.category) values.matchingMode = defaultMode(changes.category)
  return values
}

export function draft(form: Fields): SaveTaskDraftRequest {
  const category = categories.find(c => c === form.category)
  return {
    title: form.title?.trim(), description: form.description?.trim(), category,
    matchingMode: form.matchingMode === 'DIRECT_ACCEPT' || form.matchingMode === 'APPLICATION'
      ? form.matchingMode : defaultMode(category),
    campus: campuses.find(c => c === form.campus),
    location: form.location?.trim(), deliveryLocation: form.deliveryLocation?.trim() || undefined,
    deadline: form.deadline || undefined, deliveryDeadline: form.deliveryDeadline || undefined,
    rewardType: rewardTypes.find(t => t === form.rewardType),
    rewardAmount: form.rewardType === 'ONLINE' && form.rewardAmount ? Number(form.rewardAmount) : undefined,
    rewardDescription: form.rewardDescription?.trim() || undefined,
    completionStandard: form.completionStandard?.trim(), requiresProof: form.requiresProof ?? false,
    routeHint: form.routeHint?.trim() || undefined
  }
}

export function draftGaps(data: SaveTaskDraftRequest, now = Date.now()): string[] {
  const gaps: string[] = []
  if (!data.category) gaps.push('任务类型')
  if (!data.title?.trim()) gaps.push('标题')
  if (!data.description?.trim()) gaps.push('任务说明')
  if (!data.completionStandard?.trim()) gaps.push('验收要求')
  if (!data.campus) gaps.push('校区')
  if (!data.location?.trim()) gaps.push('任务地点')
  if (!(timestamp(data.deadline) > now)) gaps.push('招募截止')
  if (!(timestamp(data.deliveryDeadline) > Math.max(now, timestamp(data.deadline) || now)) ||
    timestamp(data.deliveryDeadline) > now + 30 * 86400000) gaps.push('交付截止')
  if (!data.rewardType || data.rewardType === 'ONLINE' && !data.rewardAmount ||
    data.rewardType === 'OFFLINE' && !data.rewardDescription?.trim()) gaps.push('任务报酬')
  return gaps
}

export function publication(data: SaveTaskDraftRequest): CreateTaskRequest | undefined {
  const { category, title, description, campus, location, deadline, deliveryDeadline, rewardType, completionStandard } = data
  if (!category || !title || !description || !campus || !location || !deadline || !deliveryDeadline ||
    !rewardType || !completionStandard) return
  return { ...data, category, title, description, campus, location, deadline, deliveryDeadline, rewardType,
    completionStandard, requiresProof: data.requiresProof ?? false }
}

export function edit(data: CreateTaskRequest, termsVersion: number): EditTaskRequest {
  return { ...data, termsVersion }
}

export interface FormIssue {
  field: keyof Fields
  message: string
}

export function validation(data: SaveTaskDraftRequest, partial: boolean, balance?: number, createdAt?: string,
  now = Date.now()): FormIssue | undefined {
  if (data.rewardAmount != null && (!Number.isInteger(data.rewardAmount) || data.rewardAmount < 1 ||
    data.rewardAmount > 2147483647)) return { field: 'rewardAmount', message: '请输入正整数金额（元）' }
  if (partial) return
  if (!data.category) return { field: 'category', message: '请选择任务类型' }
  if (!data.title) return { field: 'title', message: '请填写标题' }
  if (!data.description) return { field: 'description', message: '请填写任务说明' }
  if (!data.completionStandard) return { field: 'completionStandard', message: '请填写验收要求' }
  if (!data.campus) return { field: 'campus', message: '请选择校区' }
  if (!data.location) return { field: 'location', message: '请填写地点' }
  if (!(timestamp(data.deadline) > now)) return { field: 'deadline', message: '请选择未来的招募截止时间' }
  if (!(timestamp(data.deliveryDeadline) > timestamp(data.deadline))) return { field: 'deliveryDeadline', message: '交付截止须晚于招募截止' }
  if (timestamp(data.deliveryDeadline) > (timestamp(createdAt) || now) + 30 * 86400000) {
    return { field: 'deliveryDeadline', message: '交付截止不能超过发单后 30 天' }
  }
  if (!data.rewardType) return { field: 'rewardType', message: '请选择报酬方式' }
  if (data.rewardType === 'ONLINE') {
    if (!data.rewardAmount) return { field: 'rewardAmount', message: '请输入正整数金额（元）' }
    if (!createdAt && balance != null && data.rewardAmount > balance) return { field: 'rewardAmount', message: '可用积分不足，请调低报酬金额' }
  }
  if (data.rewardType === 'OFFLINE' && !data.rewardDescription) return { field: 'rewardDescription', message: '请填写线下报酬说明' }
}
