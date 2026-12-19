import { computed, ref, watch, type ComputedRef } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { listMyTasks, listPendingTasks } from '@/api/account'
import { pageMyApplications, pageTaskDrafts } from '@/api/task'
import type { Query } from '@/api/types'
import { applicationStatuses, taskSorts, taskStatuses } from '@/constants/task'
import { useRequest } from '@/composables/useRequest'
import { recordItem, roleRecord, taskRecordQuery, taskRecordTime, type TaskRecord } from './taskOverview'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'

export type TaskBoard = 'overview' | 'published' | 'applications' | 'accepted' | 'drafts'

const pageSize = 12
const recordSorts = {
  applications: { NEWEST: '最新申请', OLDEST: '最早申请' },
  accepted: { NEWEST: '最新接单', OLDEST: '最早接单' },
  drafts: { NEWEST: '最近编辑', OLDEST: '最早编辑' }
} satisfies Record<Exclude<TaskBoard, 'overview' | 'published'>, Record<NonNullable<Query<'pageTaskDrafts'>['sortBy']>, string>>

function option<T extends string>(choices: Record<T, string>, value: unknown): T | undefined {
  return typeof value === 'string' && Object.hasOwn(choices, value) ? value as T : undefined
}

export function useTaskRecords(board: ComputedRef<TaskBoard>) {
  const route = useRoute()
  const router = useRouter()
  const session = useSessionStore()
  const needsVerification = computed(() => board.value === 'drafts' && !session.identity?.verified)
  const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q.trim() || undefined : undefined)
  const searchText = ref('')
  watch([keyword, board], () => { searchText.value = keyword.value ?? '' }, { immediate: true })

  const taskSort = computed(() => option(taskSorts, route.query.sort) ?? 'CREATED_AT_DESC')
  const recordSort = computed(() => route.query.sort === 'OLDEST' ? 'OLDEST' : 'NEWEST')
  const sorts = computed(() => board.value === 'published' || board.value === 'overview' ? taskSorts : recordSorts[board.value])
  const sort = computed(() => board.value === 'published' ? taskSort.value : recordSort.value)
  const scope = computed(() => {
    const value = route.query.status
    switch (board.value) {
      case 'published':
      case 'accepted':
        return { kind: board.value, statuses: taskStatuses, status: option(taskStatuses, value) } as const
      case 'applications':
        return { kind: 'applications', statuses: applicationStatuses, status: option(applicationStatuses, value) } as const
      default:
        return { kind: board.value, statuses: undefined, status: undefined } as const
    }
  })
  const status = computed(() => scope.value.status)
  const statuses = computed(() => scope.value.statuses)
  const filtered = computed(() => !!keyword.value || !!status.value)

  async function filter(key: 'q' | 'sort' | 'status', value: string) {
    const reset = key === 'sort' && (value === 'CREATED_AT_DESC' || value === 'NEWEST')
    const next = reset ? undefined : value.trim() || undefined
    if (key === 'q' && next === keyword.value && page.value === 1) return
    const failure = await router.replace({ query: { ...taskRecordQuery(route.query), board: board.value, [key]: next, page: undefined } })
    if (key === 'q' && failure) searchText.value = keyword.value ?? ''
  }

  const page = computed({
    get: () => Math.max(1, Math.floor(Number(route.query.page) || 1)),
    set: value => { void router.replace({ query: { ...taskRecordQuery(route.query), page: value > 1 ? value : undefined } }) }
  })

  async function fetchRecords() {
    const params = { page: page.value, size: pageSize, keyword: keyword.value }
    const byTime = { ...params, sortBy: recordSort.value } as const
    const { kind, status } = scope.value
    switch (kind) {
      case 'published':
        return { kind, result: await listMyTasks({ ...params, role: 'REQUESTER', status, sortBy: taskSort.value }) } as const
      case 'applications':
        return { kind, result: await pageMyApplications({ ...byTime, status }) } as const
      case 'overview':
        return { kind, result: await listPendingTasks({ page: page.value, size: pageSize }) } as const
      case 'accepted':
        return { kind, result: await listMyTasks({ ...byTime, role: 'PROVIDER', status }) } as const
      case 'drafts':
        if (!needsVerification.value) return { kind, result: await pageTaskDrafts(byTime) } as const
    }
  }

  const { data: records, load, loading, error } = useRequest<Awaited<ReturnType<typeof fetchRecords>>>()
  async function reload() {
    const current = page.value
    await load(fetchRecords)
    const result = records.value?.result
    if (route.name !== 'my-tasks' || loading.value || error.value || current !== page.value) return
    if (!result || result.items?.length || current === 1) return
    const lastPage = Math.max(1, Math.ceil((result.total ?? 0) / pageSize))
    void router.replace({ query: { ...route.query, page: lastPage > 1 ? lastPage : undefined } })
  }
  const overview = useTaskOverviewStore()
  watch(() => overview.revision, () => {
    if (board.value !== 'drafts') void reload()
  })
  watch([board, status, sort, keyword, page, needsVerification], () => {
    records.value = undefined
    void reload()
  }, { immediate: true })

  const rows = computed<TaskRecord[]>(() => {
    const data = records.value
    switch (data?.kind) {
      case 'overview':
        return (data.result.items ?? []).map(item => ({ item }))
      case 'published':
      case 'accepted':
        return (data.result.items ?? []).map(task => roleRecord(task, data.kind === 'published' ? 'REQUESTER' : 'PROVIDER'))
      case 'applications':
        return (data.result.items ?? []).map(({ task, application }) => ({
          item: recordItem(task ?? { id: application?.taskId }, 'PROVIDER'),
          application, time: taskRecordTime(application?.createdAt, '申请')
        }))
      default: return []
    }
  })
  return { records, rows, loading, error, reload, page, filter, filtered, searchText, statuses, status, sorts, sort, needsVerification }
}
