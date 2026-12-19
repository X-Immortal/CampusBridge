import { computed, ref, watch } from 'vue'
import { defineStore } from 'pinia'
import { useRoute, useRouter, type LocationQuery } from 'vue-router'
import { discoveryQuery, feedView, searchTerm, type FeedView } from '@/composables/discovery'
import { useSessionStore } from './session'

export const useDiscoverySearch = defineStore('discovery-search', () => {
  const route = useRoute()
  const router = useRouter()
  const session = useSessionStore()
  const current = computed(() => route.name === 'home' ? route.query : {})
  const keyword = computed(() => searchTerm(current.value))
  const view = computed(() => feedView(current.value))
  const text = ref('')
  const recent = ref<string[]>([])
  let origin: LocationQuery = {}
  let originTop = 0
  let content: LocationQuery = {}

  watch(() => session.sessionVersion, () => {
    recent.value = []
    origin = content = {}
    originTop = 0
    text.value = ''
  })
  watch(() => route.fullPath, () => {
    text.value = keyword.value
    if (route.name !== 'home') return
    if (view.value !== 'people') content = current.value
  }, { immediate: true })

  function leave() {
    text.value = ''
    if (!keyword.value) return
    void router.push({ name: 'home', query: origin, state: { discoveryTop: originTop } })
  }

  function submit(next: FeedView = view.value, value = text.value) {
    const q = value.trim()
    if (!q) return leave()
    if (!keyword.value) {
      origin = content = current.value
      originTop = route.name === 'home' ? window.scrollY : 0
    }
    recent.value = [q, ...recent.value.filter(word => word !== q)].slice(0, 5)
    const base = view.value === 'people' ? content : current.value
    text.value = q
    void router.push({ name: 'home', query: { ...discoveryQuery(base, next), q } })
  }

  function chooseView(next: FeedView) {
    if (keyword.value) return submit(next)
    void router.push({ name: 'home', query: discoveryQuery(current.value, next) })
  }

  return { text, keyword, view, recent, submit, leave, chooseView }
})
