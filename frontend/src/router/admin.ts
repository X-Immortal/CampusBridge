import type { RouteRecordRaw } from 'vue-router'

const routes = [
  { path: '', name: 'admin-dashboard', component: () => import('@/views/admin/AdminDashboardView.vue') },
  { path: 'users', name: 'admin-users', component: () => import('@/views/admin/AdminUsersView.vue') },
  { path: 'verifications', name: 'admin-verifications', component: () => import('@/views/admin/AdminVerificationQueue.vue') },
  { path: 'content-reviews', name: 'admin-content-reviews', component: () => import('@/views/admin/AdminContentQueue.vue') },
  { path: 'content-reviews/:id(\\d+)', name: 'admin-content-review', component: () => import('@/views/admin/AdminContentReview.vue') },
  { path: 'reports', name: 'admin-reports', component: () => import('@/views/admin/AdminReportTargets.vue') },
  { path: 'reports/targets/:targetType(POST|REPLY|TASK|USER|MESSAGE)/:targetId(\\d+)', name: 'admin-report-target', component: () => import('@/views/admin/AdminReportTarget.vue') },
  { path: 'reports/:id(\\d+)', name: 'admin-report-evidence', component: () => import('@/views/admin/AdminReportEvidence.vue') },
  { path: 'disputes', name: 'admin-disputes', component: () => import('@/views/admin/AdminDisputeQueue.vue') },
  { path: 'disputes/:id(\\d+)', name: 'admin-dispute', component: () => import('@/views/admin/AdminDisputeDetail.vue') },
  { path: 'posts/:id(\\d+)', name: 'admin-archived-post', component: () => import('@/views/admin/AdminArchivedPost.vue') }
] satisfies RouteRecordRaw[]

export default routes
