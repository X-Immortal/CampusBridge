import { defineStore } from 'pinia'
import { onScopeDispose, ref } from 'vue'
import { useRouter, type RouteLocationRaw } from 'vue-router'
import { useSessionStore } from './session'

export const useBrowsing = defineStore('browsing', () => {
  const session = useSessionStore()
  const router = useRouter()
  const desktop = window.matchMedia('(min-width: 881px)')
  const wide = ref(desktop.matches)
  function resize() { wide.value = desktop.matches }
  desktop.addEventListener('change', resize)
  onScopeDispose(() => desktop.removeEventListener('change', resize))

  function requireLogin() {
    if (session.identity) return true
    if (router.hasRoute('login')) void router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
    return false
  }

  function opensInNewTab(to: RouteLocationRaw) {
    if (!wide.value || typeof to === 'string' || !('name' in to)) return false
    if (to.name === 'user-profile') return Number(to.params?.userId) !== session.identity?.id
    return to.name === 'post-detail' || to.name === 'task-detail'
  }

  // 通知、会话菜单等按钮需要在点击时同步打开，避免等待接口后被浏览器拦截。
  function openTab(to: RouteLocationRaw) {
    if (!opensInNewTab(to)) return false
    window.open(router.resolve(to).href, '_blank', 'noopener')
    return true
  }

  return { wide, requireLogin, opensInNewTab, openTab }
})
