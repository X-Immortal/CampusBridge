import { computed, reactive, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { Query } from '@/api/types'
import { rewardTypes, taskCategories } from '@/constants/task'

export type TaskFilterState = {
  category?: Query<'listTasks'>['category']
  rewardType?: Query<'listTasks'>['rewardType']
  campus?: string
  requiresProof?: boolean
}
export type ActiveTaskFilter = { key: keyof TaskFilterState; label: string }

export const campusPresets = ['仙林', '鼓楼', '浦口', '苏州'] as const

function readFilters(query: Record<string, unknown>): TaskFilterState {
  const category = typeof query.category === 'string' && query.category in taskCategories
    ? query.category as TaskFilterState['category']
    : undefined
  const rewardType = typeof query.rewardType === 'string' && query.rewardType in rewardTypes
    ? query.rewardType as TaskFilterState['rewardType']
    : undefined
  return {
    category,
    rewardType,
    campus: typeof query.campus === 'string' && query.campus ? query.campus : undefined,
    requiresProof: query.requiresProof === 'true' ? true : query.requiresProof === 'false' ? false : undefined
  }
}

/** 任务大厅的筛选条件以路由 query 为唯一来源，左栏与顶部工具条共用同一份状态。 */
export function useTaskFilters() {
  const route = useRoute()
  const router = useRouter()
  const form = reactive<TaskFilterState>(readFilters(route.query))

  function sync() {
    void router.replace({
      query: {
        ...route.query,
        category: form.category,
        rewardType: form.rewardType,
        campus: form.campus,
        requiresProof: form.requiresProof === undefined ? undefined : String(form.requiresProof)
      }
    })
  }

  function choose<Key extends keyof TaskFilterState>(key: Key, value: TaskFilterState[Key]) {
    form[key] = value
    sync()
  }

  function clearSecondary() {
    form.rewardType = undefined
    form.campus = undefined
    form.requiresProof = undefined
    sync()
  }

  function reset() {
    form.category = undefined
    clearSecondary()
  }

  const secondaryTags = computed<ActiveTaskFilter[]>(() => {
    const tags: ActiveTaskFilter[] = []
    if (form.rewardType) tags.push({ key: 'rewardType', label: rewardTypes[form.rewardType] })
    if (form.campus) tags.push({ key: 'campus', label: form.campus })
    if (form.requiresProof !== undefined) {
      tags.push({ key: 'requiresProof', label: form.requiresProof ? '需要附图' : '不需要附图' })
    }
    return tags
  })

  const activeTags = computed<ActiveTaskFilter[]>(() => {
    const tags: ActiveTaskFilter[] = []
    if (form.category) tags.push({ key: 'category', label: taskCategories[form.category] })
    return [...tags, ...secondaryTags.value]
  })

  watch(() => route.query, () => {
    Object.assign(form, readFilters(route.query))
  })

  return { form, choose, clearSecondary, reset, activeTags }
}
