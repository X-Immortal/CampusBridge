import { uuidPattern } from '@/api/uuid'
import { useSessionStore } from '@/stores/session'
import type { RouteRecordRaw } from 'vue-router'

const postEditor = () => import('@/views/community/PostPublishView.vue')
const reports = () => import('@/views/report/ReportCenterView.vue')

export default [
  { path: 'posts', name: 'posts', redirect: to => ({ name: 'home', query: { ...to.query, view: 'posts' } }) },
  {
    path: 'posts/new', name: 'post-publish',
    component: postEditor,
    meta: { title: '发布帖子', auth: true, layout: 'post-editor' }
  },
  {
    path: `posts/:postId(${uuidPattern})/edit`, name: 'post-edit',
    component: postEditor,
    meta: { title: '编辑帖子', auth: true, layout: 'post-editor' }
  },
  {
    path: `posts/:postId(${uuidPattern})`, name: 'post-detail',
    component: () => import('@/views/community/PostDetailView.vue'),
    meta: { title: '帖子详情', section: 'home', inheritSection: true, layout: 'post' }
  },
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
  {
    path: 'workspace/reports', name: 'reports',
    component: reports,
    meta: { title: '我的举报', auth: true, section: 'account' }
  },
  {
    path: `workspace/reports/:reportId(${uuidPattern})/decision`, name: 'report-decision',
    component: () => import('@/views/report/ReportDecisionView.vue'),
    meta: { title: '举报处理结果', auth: true, section: 'messages' }
  }
] satisfies RouteRecordRaw[]
