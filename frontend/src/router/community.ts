import type { RouteRecordRaw } from 'vue-router'

const myPosts = () => import('@/views/community/MyPostsView.vue')
const postEditor = () => import('@/views/community/PostPublishView.vue')
const reports = () => import('@/views/report/ReportCenterView.vue')

export default [
  { path: 'posts', name: 'posts', redirect: to => ({ name: 'home', query: { ...to.query, view: 'posts' } }) },
  { path: 'posts/new', name: 'post-publish', component: postEditor, meta: { auth: true } },
  { path: 'posts/:postId(\\d+)/edit', name: 'post-edit', component: postEditor, meta: { auth: true } },
  { path: 'posts/:postId(\\d+)', name: 'post-detail', component: () => import('@/views/community/PostDetailView.vue') },
  { path: 'workspace/posts', name: 'my-posts', component: myPosts, meta: { auth: true } },
  { path: 'workspace/marked-posts', name: 'marked-posts', redirect: to => ({ name: 'my-posts', query: { ...to.query, board: 'marked' } }) },
  { path: 'workspace/replies', name: 'replied-posts', redirect: to => ({ name: 'my-posts', query: { ...to.query, board: 'replied' } }) },
  { path: 'workspace/reports', name: 'reports', component: reports, meta: { auth: true } },
  { path: 'workspace/reports/:reportId(\\d+)/decision', name: 'report-decision', component: reports, meta: { auth: true } }
] satisfies RouteRecordRaw[]
