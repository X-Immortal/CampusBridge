import { inject, provide, ref, watchEffect, type InjectionKey, type Ref } from 'vue'
import { useRoute, type RouteLocationNormalizedLoaded } from 'vue-router'

const detailTitle: InjectionKey<Ref<string>> = Symbol('detailTitle')

function routeTitle({ name, query, meta }: RouteLocationNormalizedLoaded) {
  if (name === 'discovery') {
    if (typeof query.q === 'string' && query.q.trim()) return `搜索「${query.q.trim()}」`
    if (query.tab === 'tasks') return '找任务'
    if (query.tab === 'posts') return '看帖子'
  }
  if (name === 'account') {
    if (query.tab === 'security') {
      if (query.panel === 'email') return '更换邮箱'
      if (query.panel === 'password') return '修改密码'
      return '账号安全'
    }
    switch (query.tab) {
      case 'verification': return '校园实名'
      case 'blocks': return '黑名单'
      case 'points': return '积分账户'
      case 'reports': return '我的举报'
    }
  }
  if (name === 'my-tasks' && query.tab === 'drafts') return '草稿箱'
  if (name === 'messages' && query.tab === 'notifications') return '通知'
  return meta.title
}

export function useDocumentTitle() {
  const route = useRoute()
  const detail = ref('')
  provide(detailTitle, detail)
  watchEffect(() => {
    const text = detail.value || routeTitle(route)
    document.title = text ? `${text} · CampusBridge` : 'CampusBridge 校园互助服务平台'
  })
}

export function usePageTitle(title: () => string | undefined) {
  const detail = inject(detailTitle)
  if (!detail) return
  watchEffect(onCleanup => {
    const text = title()?.trim()
    if (!text) return
    detail.value = text
    onCleanup(() => { detail.value = '' })
  })
}
