import { computed, ref, watch, type ComputedRef } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { listMyFulfillments, listMyTasks } from '@/api/account'
import { pageMyApplications, pageTaskDrafts } from '@/api/task'
import type { Query } from '@/api/types'
import { applicationStatuses, fulfillmentRoles, fulfillmentStatuses, taskSorts, taskStatuses } from '@/constants/task'
import { useRequest } from '@/composables/useRequest'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'

export type TaskBoard = 'overview' | 'published' | 'applications' | 'accepted' | 'drafts' | 'history'

const pageSize = 12
const fulfillmentSorts = { NEWEST: '最新接单', OLDEST: '最早接单' }
const recordSorts = {
  applications: { NEWEST: '最新申请', OLDEST: '最早申请' },
  accepted: fulfillmentSorts,
  history: fulfillmentSorts,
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

  const role = computed(() => board.value === 'accepted' ? 'PROVIDER' : option(fulfillmentRoles, route.query.role))
  const taskSort = computed(() => option(taskSorts, route.query.sort) ?? 'CREATED_AT_DESC')
  const recordSort = computed(() => route.query.sort === 'OLDEST' ? 'OLDEST' : 'NEWEST')
  const sorts = computed(() => board.value === 'published' || board.value === 'overview' ? taskSorts : recordSorts[board.value])
  const sort = computed(() => board.value === 'published' ? taskSort.value : recordSort.value)
  const scope = computed(() => {
    const value = route.query.status
    switch (board.value) {
      case 'published':
        return { kind: 'published', statuses: taskStatuses, status: option(taskStatuses, value) } as const
      case 'applications':
        return { kind: 'applications', statuses: applicationStatuses, status: option(applicationStatuses, value) } as const
      case 'accepted':
      case 'history':
        return { kind: 'fulfillments', statuses: fulfillmentStatuses, status: option(fulfillmentStatuses, value) } as const
      default:
        return { kind: board.value, statuses: undefined, status: undefined } as const
    }
  })
  const status = computed(() => scope.value.status)
  const statuses = computed(() => scope.value.statuses)
  const filtered = computed(() => !!keyword.value || !!status.value || (board.value === 'history' && !!role.value))

  function filter(key: 'q' | 'sort' | 'status' | 'role', value: string) {
    const reset = key === 'sort' && (value === 'CREATED_AT_DESC' || value === 'NEWEST')
    const next = reset ? undefined : value.trim() || undefined
    void router.replace({ query: { ...route.query, collaboration: undefined, board: board.value, [key]: next, page: undefined } })
  }

  const page = computed({
    get: () => Math.max(1, Math.floor(Number(route.query.page) || 1)),
    set: value => { void router.replace({ query: { ...route.query, collaboration: undefined, page: value > 1 ? value : undefined } }) }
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
      case 'fulfillments':
        return { kind, result: await listMyFulfillments({ ...byTime, role: role.value, status }) } as const
      case 'drafts':
        if (!needsVerification.value) return { kind, result: await pageTaskDrafts(byTime) } as const
    }
  }

  const { data: records, load, loading, error } = useRequest<Awaited<ReturnType<typeof fetchRecords>>>()
  async function reload() {
    const current = page.value
    await load(fetchRecords)
    const result = records.value?.result
    if (loading.value || error.value || current !== page.value || !result || result.items?.length || current === 1) return
    page.value = Math.max(1, Math.ceil((result.total ?? 0) / pageSize))
  }
  const overview = useTaskOverviewStore()
  watch(() => overview.revision, () => {
    if (route.query.collaboration && board.value !== 'overview') void reload()
  })
  watch([board, status, sort, role, keyword, page, needsVerification], () => {
    records.value = undefined
    void reload()
  }, { immediate: true })

  return { records, loading, error, reload, page, filter, filtered, searchText, statuses, status, role, sorts, sort, needsVerification }
}
