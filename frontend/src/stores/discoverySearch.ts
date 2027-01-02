import { computed, ref, watch } from 'vue'
import { defineStore } from 'pinia'
import { useRoute, useRouter, type LocationQuery } from 'vue-router'
import { discoveryQuery, feedView, searchTerm, type FeedView } from '@/composables/discovery'
import { useSessionStore } from './session'

export const useDiscoverySearch = defineStore('discovery-search', () => {
  const route = useRoute()
  const router = useRouter()
  const session = useSessionStore()
  const current = computed(() => route.name === 'discovery' ? route.query : {})
  const keyword = computed(() => searchTerm(current.value))
  const keywordLabel = computed(() => {
    const characters = Array.from(keyword.value)
    return characters.length > 16 ? characters.slice(0, 16).join('') + '…' : keyword.value
  })
  const view = computed(() => feedView(current.value))
  const text = ref('')
  const recent = ref<string[]>([])
  const expandedKeyword = ref('')
  const returnTarget = ref({ name: 'discovery', query: {} as LocationQuery, state: { discoveryTop: 0 } })
  let content: LocationQuery = {}

  watch(() => session.sessionVersion, () => {
    recent.value = []
    expandedKeyword.value = ''
    content = {}
    returnTarget.value = { name: 'discovery', query: {}, state: { discoveryTop: 0 } }
    text.value = ''
  })
  watch(() => route.fullPath, () => {
    text.value = keyword.value
    if (route.name !== 'discovery') return
    if (keyword.value !== expandedKeyword.value) expandedKeyword.value = ''
    if (view.value !== 'people') content = current.value
  }, { immediate: true })

  function leave() {
    text.value = ''
    if (!keyword.value) return
    void router.push(returnTarget.value)
  }

  function submit(next: FeedView = view.value, value = text.value) {
    const q = value.trim()
    if (!q) return leave()
    if (!keyword.value) {
      content = current.value
      returnTarget.value = {
        name: 'discovery', query: current.value,
        state: { discoveryTop: route.name === 'discovery' ? window.scrollY : 0 }
      }
    }
    recent.value = [q, ...recent.value.filter(word => word !== q)].slice(0, 5)
    const base = view.value === 'people' ? content : current.value
    text.value = q
    void router.push({ name: 'discovery', query: { ...discoveryQuery(base, next), q } })
  }

  function chooseView(next: FeedView) {
    if (keyword.value) return submit(next)
    void router.push({ name: 'discovery', query: discoveryQuery(current.value, next) })
  }

  return { text, keyword, keywordLabel, view, recent, expandedKeyword, returnTarget, submit, leave, chooseView }
})
