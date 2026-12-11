import type { RouteRecordRaw } from 'vue-router'

const routes: RouteRecordRaw[] = [
  { path: 'tasks', name: 'tasks', redirect: to => ({ name: 'home', query: { ...to.query, view: 'tasks' } }) },
  { path: 'tasks/new', name: 'task-publish', component: () => import('@/views/task/TaskPublishView.vue'), meta: { auth: true } },
  { path: 'tasks/:taskId(\\d+)', name: 'task-detail', component: () => import('@/views/task/TaskDetailView.vue') },
  { path: 'tasks/:taskId(\\d+)/repost', name: 'task-repost', component: () => import('@/views/task/TaskPublishView.vue'), meta: { auth: true } },
  { path: 'workspace', redirect: { name: 'my-fulfillments' } },
  { path: 'workspace/tasks', alias: '/tasks/mine', name: 'my-tasks', component: () => import('@/views/task/MyTasksView.vue'), meta: { auth: true } },
  { path: 'workspace/tasks/:taskId(\\d+)', alias: '/tasks/mine/:taskId(\\d+)', redirect: to => ({ name: 'task-detail', params: { taskId: to.params.taskId }, query: to.query }) },
  { path: 'workspace/drafts', name: 'task-drafts', component: () => import('@/views/task/TaskDraftsView.vue'), meta: { auth: true } },
  { path: 'workspace/drafts/:draftId(\\d+)', name: 'task-draft-edit', component: () => import('@/views/task/TaskPublishView.vue'), meta: { auth: true } },
  { path: 'workspace/applications', name: 'task-applications', component: () => import('@/views/task/MyApplicationsView.vue'), meta: { auth: true } },
  { path: 'workspace/fulfillments', name: 'my-fulfillments', component: () => import('@/views/task/MyFulfillmentsView.vue'), meta: { auth: true } },
  { path: 'fulfillments/:fulfillmentId(\\d+)', name: 'fulfillment-detail', component: () => import('@/views/task/FulfillmentDetailView.vue'), meta: { auth: true } },
  { path: 'disputes/:disputeId(\\d+)', name: 'dispute-detail', component: () => import('@/views/task/DisputeDetailView.vue'), meta: { auth: true } }
]

export default routes
