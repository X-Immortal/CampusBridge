import type { RouteRecordRaw } from 'vue-router'

const myTasks = () => import('@/views/task/MyTasksView.vue')

const routes: RouteRecordRaw[] = [
  { path: 'tasks', name: 'tasks', redirect: to => ({ name: 'home', query: { ...to.query, view: 'tasks' } }) },
  { path: 'tasks/new', name: 'task-publish', component: () => import('@/views/task/TaskPublishView.vue'), meta: { title: '发布任务', auth: true } },
  { path: 'tasks/:taskId(\\d+)', name: 'task-detail', meta: { title: '任务详情' }, component: () => import('@/views/task/TaskDetailView.vue') },
  { path: 'tasks/:taskId(\\d+)/candidates', name: 'task-candidates', component: () => import('@/views/task/TaskDetailView.vue'), meta: { title: '选择接单人', auth: true } },
  { path: 'tasks/:taskId(\\d+)/repost', name: 'task-repost', component: () => import('@/views/task/TaskPublishView.vue'), meta: { title: '再发类似任务', auth: true } },
  { path: 'workspace', redirect: { name: 'my-tasks' } },
  { path: 'workspace/tasks', alias: '/tasks/mine', name: 'my-tasks', component: myTasks, meta: { title: '我的任务', auth: true } },
  { path: 'workspace/tasks/:taskId(\\d+)', alias: '/tasks/mine/:taskId(\\d+)', redirect: to => ({ name: 'task-detail', params: { taskId: to.params.taskId }, query: to.query }) },
  {
    path: 'workspace/applications', name: 'task-applications',
    redirect: to => ({ name: 'my-tasks', query: { ...to.query, board: 'applications' } })
  },
  {
    path: 'workspace/drafts', name: 'task-drafts',
    redirect: to => ({ name: 'my-tasks', query: { ...to.query, board: 'drafts' } })
  },
  { path: 'workspace/drafts/:draftId(\\d+)', name: 'task-draft-edit', component: () => import('@/views/task/TaskPublishView.vue'), meta: { title: '编辑草稿', auth: true } },
  { path: 'tasks/:taskId(\\d+)/edit', name: 'task-edit', component: () => import('@/views/task/TaskPublishView.vue'), meta: { title: '编辑任务', auth: true } },
  {
    path: 'tasks/:taskId(\\d+)/review', name: 'task-review', children: [], meta: { auth: true },
    beforeEnter: to => ({ name: 'task-detail', params: to.params, query: { ...to.query, focus: 'review' } })
  },
  { path: 'disputes/:disputeId(\\d+)', name: 'dispute-detail', component: () => import('@/views/task/DisputeDetailView.vue'), meta: { title: '平台处理详情', auth: true } }
]

export default routes
