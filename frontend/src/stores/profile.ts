import { defineStore } from 'pinia'
import { watch } from 'vue'
import { getMyProfile, updateMyProfile, uploadAvatar } from '@/api/account'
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

  async function save(values: JsonBody<'updateMyProfile'>) {
    const updated = await updateMyProfile(values)
    reset(updated)
    announceChange({ kind: 'profile' })
  }

  async function saveAvatar(file: File) {
    const { avatarUrl } = await uploadAvatar(file)
    if (profile.value) reset({ ...profile.value, avatarUrl })
    announceChange({ kind: 'profile' })
  }

  return { profile, loading, error, reload, save, saveAvatar }
})
