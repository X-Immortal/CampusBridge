import { computed } from 'vue'
import { getRecommendedTags } from '@/api/community'
import { useRequest } from '@/composables/useRequest'

export function usePostTopics() {
  const { data, load } = useRequest<string[]>()
  const topics = computed(() => data.value ?? [])
  return { topics, loadTopics: () => load(getRecommendedTags) }
}
