import { uuidPattern } from '@/api/uuid'
import type { RouteRecordRaw } from 'vue-router'

export default [
  {
    path: 'account', name: 'account',
    component: () => import('@/views/account/AccountView.vue'),
    meta: {
      title: '个人资料', auth: true, section: 'account',
      resolveTab: ({ query }) => ['verification', 'points', 'security', 'blocks', 'reports'].find(tab => tab === query.tab) ?? 'profile'
    }
  },
  {
    path: `account/reports/:reportId(${uuidPattern})`, name: 'report-decision',
    component: () => import('@/views/report/ReportDecisionView.vue'),
    meta: { title: '举报处理结果', auth: true, section: 'account' }
  }
] satisfies RouteRecordRaw[]
