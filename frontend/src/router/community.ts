import type { RouteRecordRaw } from 'vue-router'

const postList = () => import('@/views/community/PostListView.vue')
const reports = () => import('@/views/report/ReportCenterView.vue')

export default [
  { path: 'posts', name: 'posts', component: postList },
  { path: 'posts/:postId(\\d+)', name: 'post-detail', component: () => import('@/views/community/PostDetailView.vue') },
  { path: 'workspace/posts', name: 'my-posts', component: postList, props: { initialTab: 'mine' }, meta: { auth: true } },
  { path: 'workspace/marked-posts', name: 'marked-posts', component: postList, props: { initialTab: 'marked' }, meta: { auth: true } },
  { path: 'workspace/replies', name: 'replied-posts', component: postList, props: { initialTab: 'replied' }, meta: { auth: true } },
  { path: 'reports', name: 'reports', component: reports, meta: { auth: true } },
  { path: 'reports/:reportId(\\d+)/decision', name: 'report-decision', component: reports, meta: { auth: true } }
] satisfies RouteRecordRaw[]
