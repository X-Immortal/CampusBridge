import type { Services } from '../business/session'
import type {
  MyTaskApplicationView, TaskDraftView, TaskListItemView, TaskOverviewItem
} from '../business/api'
import { category, clock, relative, reward, taskState } from '../business/format'

export enum Board { Pending, Published, Accepted, Drafts, Applications }

export interface TaskRecord {
  id: number
  title: string
  status: string
  context: string
  reward: string
  time: string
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
  SELECT_PROVIDER: '前选人', SUBMIT: '前交付', RESUBMIT: '前补交', CONFIRM: '自动验收', RESPOND: '前答复'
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
    case Board.Drafts: return ['最近保存', '最早保存']
    case Board.Accepted: return ['最新接单', '最早接单']
    case Board.Applications: return ['最新申请', '最早申请']
    default: return ['最新发布', '最早发布', '截止时间最近', '截止时间最远']
  }
}

export function todo(item: TaskOverviewItem): TaskRecord {
  const action = item.nextAction
  const peer = item.peerName ? (item.myRole === 'REQUESTER' ? '接单人 ' : '发布人 ') + item.peerName : '我发布的'
  return {
    id: item.taskId ?? 0,
    title: item.title ?? '',
    status: action ? pending[action] : taskState(item.taskStatus),
    context: action === 'SELECT_PROVIDER' ? (item.candidateCount ?? 0) + ' 人待选' : peer,
    reward: reward(item.rewardType, item.rewardAmount),
    time: action && item.dueAt ? clock(item.dueAt) + ' ' + timing[action] : ''
  }
}

function task(item: TaskListItemView, provider: boolean): TaskRecord {
  const peer = provider ? item.requesterName : item.providerName
  const who = peer ? (provider ? '发布人 ' : '接单人 ') + peer : category(item.category)
  let time = clock(item.updatedAt) + ' 更新'
  if (item.status === 'OPEN') time = clock(item.deadline) + ' 招募截止'
  if (item.status === 'IN_PROGRESS') time = clock(item.deliveryDeadline) + ' 交付截止'
  return {
    id: item.id ?? 0,
    title: item.title ?? '',
    status: taskState(item.status),
    context: item.rejectionReason || (item.candidateCount ? item.candidateCount + ' 人待选' : who),
    reward: reward(item.rewardType, item.rewardAmount),
    time
  }
}

function draft(item: TaskDraftView): TaskRecord {
  return {
    id: item.id ?? 0,
    title: item.title || '未命名草稿',
    status: '草稿',
    context: item.description || '继续完善任务约定',
    reward: reward(item.rewardType, item.rewardAmount),
    time: relative(item.updatedAt) + '保存',
    version: item.draftVersion
  }
}

function application(item: MyTaskApplicationView): TaskRecord {
  const record = item.application
  return {
    id: item.task?.id ?? 0,
    title: item.task?.title || '任务已不可见',
    status: record?.status ? applications[record.status] : '',
    context: record?.message ?? '',
    reward: reward(item.task?.rewardType, item.task?.rewardAmount),
    time: clock(record?.createdAt) + ' 申请',
    unavailable: !item.task?.id
  }
}

export async function records(api: Services, board: Board, keyword: string, status: number, sort: number,
  page: number): Promise<{ items: TaskRecord[], total: number }> {
  const size = 15
  const text = keyword.trim() || undefined
  const order = sort === 1 ? 'OLDEST' : 'NEWEST'
  if (board === Board.Pending) {
    const data = (await api.tasks.taskOverview(page, size)).data.data
    return { items: data?.items?.map(todo) ?? [], total: data?.total ?? 0 }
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
