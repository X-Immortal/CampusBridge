import type { RouteRecordRaw } from 'vue-router'
import { feedView } from '@/composables/discovery'

export default [
  {
    path: '', name: 'discovery',
    component: () => import('@/views/discovery/DiscoveryView.vue'),
    meta: { title: '发现', section: 'discovery', resolveTab: to => feedView(to.query) }
  }
] satisfies RouteRecordRaw[]
