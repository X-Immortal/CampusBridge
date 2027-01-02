import type { Services } from '../business/session'
import type {
  MyTaskApplicationView, TaskDraftView, TaskListItemView, TaskOverviewItem, TasksApi
} from '../business/api'
import { category, moment, relative, taskState, timestamp } from '../business/format'

export enum Board { Pending, Published, Accepted, Drafts, Applications }

export interface TaskRecord {
  id: string
  title: string
  status: string
  context: string
  rewardType?: string
  rewardAmount?: number
  time: string
  note?: string
  warning?: boolean
  due?: boolean
  action?: TaskOverviewItem['nextAction']
  proofId?: string
  applicationId?: string
  version?: number
  unavailable?: boolean
}

const taskStatuses = ['PENDING_REVIEW', 'OPEN', 'IN_PROGRESS', 'PENDING_CONFIRMATION', 'DISPUTED',
  'COMPLETED', 'CANCELLED', 'REJECTED'] as const
const applications = {
  PENDING: '等待选人', ACCEPTED: '已选中', REJECTED: '未入选', WITHDRAWN: '已撤回', CANCELLED: '已取消'
}
const pending = {
  SELECT_PROVIDER: '待我选人', SUBMIT: '待我完成', RESUBMIT: '待我补交', CONFIRM: '待我验收', RESPOND: '待处理取消申请'
}
const timing = {
  SELECT_PROVIDER: '停止招募', SUBMIT: '前交付', RESUBMIT: '前补交', CONFIRM: '自动验收', RESPOND: '前答复'
}
const sortKeys = ['CREATED_AT_DESC', 'OLDEST', 'DEADLINE_ASC', 'DEADLINE_DESC'] as const

export function statusLabels(board: Board): string[] {
  if (board === Board.Drafts || board === Board.Pending) return []
  if (board === Board.Applications) return ['全部状态', ...Object.values(applications)]
  return ['全部状态', ...taskStatuses.map(taskState)]
}

export function sortLabels(board: Board): string[] {
  switch (board) {
    case Board.Pending: return []
    case Board.Drafts: return ['最近编辑', '最早编辑']
    case Board.Accepted: return ['最新接单', '最早接单']
    case Board.Applications: return ['最新申请', '最早申请']
    default: return ['最新发布', '最早发布', '截止时间最近', '截止时间最远']
  }
}

export function todo(item: TaskOverviewItem, now = Date.now()): TaskRecord {
  const action = item.nextAction
  const peer = item.peerName ? (item.myRole === 'REQUESTER' ? '接单人 ' : '发布人 ') + item.peerName : ''
  const due = action === 'SELECT_PROVIDER' ? item.deadline ?? item.dueAt : item.dueAt
  const overdue = timestamp(item.deliveryDeadline) < now && item.cancellationAt
  let note = ''
  let time = action && due ? moment(due, now) + ' ' + timing[action] : ''
  if (action === 'CONFIRM' && item.submittedAt) note = moment(item.submittedAt, now) + ' 提交'
  if (action === 'SUBMIT' || action === 'RESUBMIT' || action === 'RESPOND') {
    if (overdue) {
      const expiry = moment(overdue, now) + ' 自动取消'
      note = '已过交付时间' + (action === 'RESPOND' ? '，' + expiry : '')
      if (action !== 'RESPOND') time = expiry
      if (timestamp(overdue) <= now) time = '交付逾期已满 24 小时'
    } else if (action === 'RESUBMIT') note = '上次提交已退回'
    else if (action === 'RESPOND' && item.deliveryDeadline) note = moment(item.deliveryDeadline, now) + ' 前交付'
  }
  return {
    id: item.taskId ?? '',
    title: item.title ?? '',
    status: action ? pending[action] : taskState(item.taskStatus),
    context: action === 'SELECT_PROVIDER' ? (item.candidateCount ?? 0) + ' 人待选' : peer,
    rewardType: item.rewardType, rewardAmount: item.rewardAmount ?? undefined,
    time, note, action, due: true, proofId: item.proofId ?? undefined,
    warning: action === 'RESUBMIT' || (!!overdue && (action === 'SUBMIT' || action === 'RESPOND'))
  }
}

function task(item: TaskListItemView, provider: boolean): TaskRecord {
  const peer = provider ? item.requesterName : item.providerName
  const who = peer ? (provider ? '发布人 ' : '接单人 ') + peer : ''
  const expired = item.status === 'OPEN' && timestamp(item.deadline) <= Date.now()
  let time = provider ? relative(item.acceptedAt) + ' 接单' : relative(item.createdAt) + ' 发布'
  if (item.status === 'OPEN' && !expired) time = moment(item.deadline) + ' 停止招募'
  if (item.status === 'IN_PROGRESS') time = moment(item.deliveryDeadline) + ' 前交付'
  return {
    id: item.id ?? '',
    title: item.title ?? '',
    status: expired ? '招募已截止' : taskState(item.status),
    context: item.candidateCount && item.status === 'OPEN' ? item.candidateCount + ' 人待选' : who,
    note: item.rejectionReason ?? undefined, warning: !!item.rejectionReason,
    rewardType: item.rewardType, rewardAmount: item.rewardAmount ?? undefined,
    time, due: item.status === 'IN_PROGRESS' || (item.status === 'OPEN' && !expired)
  }
}

export async function latestRecords(api: TasksApi): Promise<TaskRecord[]> {
  const [accepted, published] = await Promise.all([
    api.listMyTasks(undefined, 'PROVIDER', undefined, undefined, undefined, undefined, 'NEWEST', 1, 1),
    api.listMyTasks(undefined, 'REQUESTER', undefined, undefined, undefined, undefined, 'CREATED_AT_DESC', 1, 1)
  ])
  const rows: TaskRecord[] = []
  const add = (item: TaskListItemView | undefined, provider: boolean) => {
    if (!item?.id) return
    const row = task(item, provider)
    if (!row.context) row.context = provider ? '我接的' : '我发布的'
    rows.push(row)
  }
  add(accepted.data.data?.items?.[0], true)
  add(published.data.data?.items?.[0], false)
  return rows
}

function draft(item: TaskDraftView): TaskRecord {
  return {
    id: item.id ?? '',
    title: item.title || '未命名草稿',
    status: '草稿',
    context: [category(item.category) || '未选品类', item.campus].filter(Boolean).join('  '),
    note: item.description ?? undefined,
    time: relative(item.updatedAt) + ' 编辑',
    version: item.draftVersion
  }
}

function application(item: MyTaskApplicationView): TaskRecord {
  const record = item.application
  return {
    id: item.task?.id ?? '',
    applicationId: record?.id,
    title: item.task?.title || '任务已不可见',
    status: record?.status ? applications[record.status] : '',
    context: record?.message ?? '',
    rewardType: item.task?.rewardType, rewardAmount: item.task?.rewardAmount ?? undefined,
    time: relative(record?.createdAt) + ' 申请',
    unavailable: !item.task?.id
  }
}

export async function records(api: Services, board: Board, keyword: string, status: number, sort: number,
  page: number, size = 15): Promise<{ items: TaskRecord[], total: number }> {
  const text = keyword.trim() || undefined
  const order = sort === 1 ? 'OLDEST' : 'NEWEST'
  if (board === Board.Pending) {
    const data = (await api.tasks.taskOverview(page, size)).data.data
    return { items: data?.items?.map(item => todo(item)) ?? [], total: data?.total ?? 0 }
  }
  if (board === Board.Drafts) {
    const data = (await api.tasks.pageTaskDrafts(text, order, page, size)).data.data
    return { items: data?.items?.map(draft) ?? [], total: data?.total ?? 0 }
  }
  if (board === Board.Applications) {
    const filter = Object.keys(applications)[status - 1] as keyof typeof applications | undefined
    const data = (await api.applications.pageMyApplications(filter, undefined, text, order, page, size)).data.data
    return { items: data?.items?.map(application) ?? [], total: data?.total ?? 0 }
  }
  const provider = board === Board.Accepted
  const data = (await api.tasks.listMyTasks(taskStatuses[status - 1], provider ? 'PROVIDER' : 'REQUESTER',
    text, undefined, undefined, undefined, provider ? order : sortKeys[sort], page, size)).data.data
  return { items: data?.items?.map(item => task(item, provider)) ?? [], total: data?.total ?? 0 }
}
