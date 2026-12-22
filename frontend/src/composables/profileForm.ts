import type { JsonBody, Result } from '@/api/types'

type Profile = Result<'getMyProfile'>
type Fields = JsonBody<'updateMyProfile'>
const labels = {
  nickname: '昵称', college: '所属院系', campus: '常驻校区', bio: '个人简介', interestTags: '兴趣标签', skillTags: '技能标签'
} satisfies Record<keyof Fields, string>

export function profileFields(profile?: Profile): Fields {
  return {
    nickname: profile?.nickname ?? '',
    bio: profile?.bio ?? '',
    campus: profile?.campus ?? undefined,
    college: profile?.college ?? '',
    interestTags: [...(profile?.interestTags ?? [])],
    skillTags: [...(profile?.skillTags ?? [])]
  }
}

// 本页改过的字段保留编辑前的值，直到保存或两边改成相同的值。
export function mergeProfile(base: Fields, draft: Fields, current: Profile) {
  const nextBase = profileFields(current)
  const values = profileFields(current)
  const conflicts: string[] = []
  function merge<K extends keyof Fields>(key: K) {
    const local = JSON.stringify(draft[key])
    const original = JSON.stringify(base[key])
    const remote = JSON.stringify(nextBase[key])
    if (local === original || local === remote) return
    if (original !== remote) conflicts.push(labels[key])
    values[key] = draft[key]
    nextBase[key] = base[key]
  }
  for (const key of Object.keys(labels) as (keyof Fields)[]) merge(key)
  return { base: nextBase, values, conflicts }
}
