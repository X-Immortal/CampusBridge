import { defineStore } from 'pinia'
import { watch } from 'vue'
import { getMyProfile, updateMyProfile, uploadAvatar } from '@/api/account'
import { mergeProfile, profileFields } from '@/composables/profileForm'
import type { JsonBody, Result } from '@/api/types'
import { announceChange, refreshOnChange } from '@/composables/tabChanges'
import { useRequest } from '@/composables/useRequest'
import { useSessionStore } from './session'

export const useProfileStore = defineStore('profile', () => {
  const session = useSessionStore()
  const { data: profile, loading, error, load, reset } = useRequest<Result<'getMyProfile'>>()

  function reload() {
    if (session.identity) return load(getMyProfile)
  }

  watch(() => session.identity ? session.sessionVersion : undefined, () => {
    reset()
    void reload()
  }, { immediate: true })
  refreshOnChange(change => change.kind === 'profile', reload)

  function save(base: JsonBody<'updateMyProfile'>, draft: JsonBody<'updateMyProfile'>) {
    const version = session.sessionVersion
    const snapshot = profileFields(draft)
    // 接口整份替换资料。同一浏览器串行执行读取、合并和提交，避免依赖标签页通知的到达顺序。
    async function commit() {
      if (!session.isCurrent(version)) return
      const current = await getMyProfile()
      const { values, conflicts } = mergeProfile(base, snapshot, current)
      if (conflicts.length) {
        reset(current)
        return { conflicts, current, values }
      }
      const updated = await updateMyProfile(values)
      reset(updated)
      announceChange({ kind: 'profile' })
      return { conflicts, current: updated, values }
    }
    return navigator.locks ? navigator.locks.request('campusbridge-profile', commit) : commit()
  }

  async function saveAvatar(file: File) {
    const { avatarUrl } = await uploadAvatar(file)
    if (profile.value) reset({ ...profile.value, avatarUrl })
    announceChange({ kind: 'profile' })
  }

  return { profile, loading, error, reload, save, saveAvatar }
})
