import { uuidPattern } from '@/api/uuid'
import type { RouteRecordRaw } from 'vue-router'

const inspection = () => import('@/views/admin/AdminInspection.vue')
const routes = [
  { path: 'security', name: 'admin-security', meta: { title: '账号安全' }, component: () => import('@/views/admin/AdminSecurity.vue') },
  { path: `users/:userId(${uuidPattern})`, name: 'admin-user', meta: { title: '用户详情' }, component: inspection },
  { path: `tasks/:taskId(${uuidPattern})`, name: 'admin-task', meta: { title: '任务详情' }, component: inspection },
  { path: '', name: 'admin-dashboard', meta: { title: '运营看板' }, component: () => import('@/views/admin/AdminDashboardView.vue') },
  { path: 'users', name: 'admin-users', meta: { title: '用户管理' }, component: () => import('@/views/admin/AdminUsersView.vue') },
  { path: 'verifications', name: 'admin-verifications', meta: { title: '实名审核' }, component: () => import('@/views/admin/AdminVerificationQueue.vue') },
  { path: 'content-reviews', name: 'admin-content-reviews', meta: { title: '内容审核' }, component: () => import('@/views/admin/AdminContentQueue.vue') },
  { path: `content-reviews/:id(${uuidPattern})`, name: 'admin-content-review', meta: { title: '审核详情' }, component: () => import('@/views/admin/AdminContentReview.vue') },
  { path: 'reports', name: 'admin-reports', meta: { title: '举报处理' }, component: () => import('@/views/admin/AdminReportTargets.vue') },
  { path: `reports/targets/:targetType(POST|REPLY|TASK|USER|MESSAGE)/:targetId(${uuidPattern})`, name: 'admin-report-target', meta: { title: '举报对象' }, component: () => import('@/views/admin/AdminReportTarget.vue') },
  { path: `reports/:id(${uuidPattern})`, name: 'admin-report-evidence', meta: { title: '举报详情' }, component: () => import('@/views/admin/AdminReportEvidence.vue') },
  { path: 'disputes', name: 'admin-disputes', meta: { title: '履约争议' }, component: () => import('@/views/admin/AdminDisputeQueue.vue') },
  { path: `disputes/:id(${uuidPattern})`, name: 'admin-dispute', meta: { title: '争议详情' }, component: () => import('@/views/admin/AdminDisputeDetail.vue') },
  { path: `posts/:id(${uuidPattern})`, name: 'admin-archived-post', meta: { title: '帖子存档' }, component: () => import('@/views/admin/AdminArchivedPost.vue') }
] satisfies RouteRecordRaw[]

export default routes
