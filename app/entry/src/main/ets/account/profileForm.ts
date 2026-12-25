import type { UpdateUserProfileRequest, UserProfileView } from '../business/api'
import { campuses } from '../business/format'
import { nicknameError } from './validation'

export interface ProfileDraft {
  nickname: string
  college: string
  bio: string
  campus: string
  interestTags: string[]
  skillTags: string[]
}

const fields: Record<keyof ProfileDraft, string> = {
  nickname: '昵称', college: '所属院系', campus: '常驻校区', bio: '个人简介', interestTags: '兴趣标签', skillTags: '技能标签'
}

export function profileFields(profile?: UserProfileView): ProfileDraft {
  return {
    nickname: profile?.nickname ?? '', college: profile?.college ?? '', campus: profile?.campus ?? '',
    bio: profile?.bio ?? '', interestTags: [...(profile?.interestTags ?? [])], skillTags: [...(profile?.skillTags ?? [])]
  }
}

export function profileError(form: ProfileDraft): string {
  if (!form.nickname.trim()) return '请输入昵称'
  const invalid = nicknameError(form.nickname.trim())
  if (invalid) return invalid
  if (form.bio.length > 500 || form.college.length > 100) return '个人简介最多 500 字，院系最多 100 字'
  for (const tags of [form.interestTags, form.skillTags]) {
    if (tags.length > 20) return '每组最多添加 20 个标签'
    if (tags.some(tag => !tag.trim() || tag.length > 30)) return '每个标签需要 1 至 30 字'
  }
  return ''
}

export function updateProfile(values: ProfileDraft): UpdateUserProfileRequest {
  return { ...values, nickname: values.nickname.trim(), college: values.college.trim(), bio: values.bio.trim(),
    campus: campuses.find(c => c === values.campus) }
}

// 资料接口整份替换。未编辑字段取最新值，双方修改了同一字段时交给用户选择。
export function mergeProfile(base: ProfileDraft, draft: ProfileDraft, remote: ProfileDraft) {
  const values = { ...remote }
  const conflicts: string[] = []
  function merge<K extends keyof ProfileDraft>(field: K) {
    const local = JSON.stringify(draft[field])
    const original = JSON.stringify(base[field])
    const current = JSON.stringify(remote[field])
    if (local === original || local === current) return
    if (original !== current) conflicts.push(fields[field])
    values[field] = draft[field]
  }
  for (const field of Object.keys(fields) as (keyof ProfileDraft)[]) merge(field)
  return { values, conflicts }
}
