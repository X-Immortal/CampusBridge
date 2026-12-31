import type { Preferences } from './assistantApi'
import { campuses, categories } from '../business/format'

export interface PreferenceForm {
  campuses: string[]
  categories: string[]
  windows: string[]
  reward: string
  style: string
  privacy: number
}

export function preferenceForm(value: Preferences = {}): PreferenceForm {
  const avoid = value.privacyPreferences?.avoidPreciseDormInPublicText
  return {
    campuses: value.preferredCampuses?.slice() ?? [],
    categories: value.preferredTaskCategories?.slice() ?? [],
    windows: value.typicalAvailableWindows?.slice() ?? [],
    reward: value.rewardPreference ?? '',
    style: value.communicationStyle ?? '',
    privacy: avoid == null ? 0 : avoid ? 1 : 2
  }
}

export function changedPreferences(before: PreferenceForm, form: PreferenceForm): Preferences {
  const patch: Preferences = {}
  if (before.campuses.length !== form.campuses.length || before.campuses.some(item => !form.campuses.includes(item))) {
    const selected = campuses.filter(name => form.campuses.includes(name))
    patch.preferredCampuses = selected.length ? selected : null
  }
  if (before.categories.length !== form.categories.length || before.categories.some(item => !form.categories.includes(item))) {
    const selected = categories.filter(name => form.categories.includes(name))
    patch.preferredTaskCategories = selected.length ? selected : null
  }
  if (JSON.stringify(before.windows) !== JSON.stringify(form.windows)) {
    patch.typicalAvailableWindows = form.windows.length ? form.windows : null
  }
  if (before.reward !== form.reward.trim()) patch.rewardPreference = form.reward.trim() || null
  if (before.style !== form.style.trim()) patch.communicationStyle = form.style.trim() || null
  if (before.privacy !== form.privacy) {
    patch.privacyPreferences = form.privacy ? { avoidPreciseDormInPublicText: form.privacy === 1 } : null
  }
  return patch
}

export function toggleChoice(values: string[], item: string): string[] {
  return values.includes(item) ? values.filter(key => key !== item) : values.concat(item)
}
