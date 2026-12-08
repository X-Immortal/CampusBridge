import { computed } from 'vue'
import { getRecommendedTags } from '@/api/community'
import { suggestedPostTags } from '@/constants/community'
import { useRequest } from '@/composables/useRequest'

export function usePostTopics() {
  const { data, load } = useRequest<string[]>()
  const topics = computed(() => [...new Set([...(data.value ?? []).slice(0, 4), ...suggestedPostTags])].slice(0, 10))
  return { topics, loadTopics: () => load(getRecommendedTags) }
}
