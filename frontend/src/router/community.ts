import { useSessionStore } from '@/stores/session'
import type { RouteRecordRaw } from 'vue-router'

const postEditor = () => import('@/views/community/PostPublishView.vue')
const reports = () => import('@/views/report/ReportCenterView.vue')

export default [
  { path: 'posts', name: 'posts', redirect: to => ({ name: 'home', query: { ...to.query, view: 'posts' } }) },
  { path: 'posts/new', name: 'post-publish', component: postEditor, meta: { auth: true } },
  { path: 'posts/:postId(\\d+)/edit', name: 'post-edit', component: postEditor, meta: { auth: true } },
  { path: 'posts/:postId(\\d+)', name: 'post-detail', component: () => import('@/views/community/PostDetailView.vue') },
  {
    path: 'workspace/posts', name: 'my-posts', children: [], meta: { auth: true },
    beforeEnter: to => {
      const userId = useSessionStore().identity?.id
      if (!userId) return { name: 'login', query: { redirect: to.fullPath } }
      const { board, ...query } = to.query
      const tab = board === 'replied' || board === 'marked' ? board : 'posts'
      return { name: 'user-profile', params: { userId }, query: { ...query, tab } }
    }
  },
  { path: 'workspace/marked-posts', name: 'marked-posts', redirect: to => ({ name: 'my-posts', query: { ...to.query, board: 'marked' } }) },
  { path: 'workspace/replies', name: 'replied-posts', redirect: to => ({ name: 'my-posts', query: { ...to.query, board: 'replied' } }) },
  { path: 'workspace/reports', name: 'reports', component: reports, meta: { auth: true } },
  { path: 'workspace/reports/:reportId(\\d+)/decision', name: 'report-decision', component: () => import('@/views/report/ReportDecisionView.vue'), meta: { auth: true } }
] satisfies RouteRecordRaw[]
