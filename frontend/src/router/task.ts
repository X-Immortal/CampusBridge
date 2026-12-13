import type { RouteRecordRaw } from 'vue-router'

const myTasks = () => import('@/views/task/MyTasksView.vue')

const routes: RouteRecordRaw[] = [
  { path: 'tasks', name: 'tasks', redirect: to => ({ name: 'home', query: { ...to.query, view: 'tasks' } }) },
  { path: 'tasks/new', name: 'task-publish', component: () => import('@/views/task/TaskPublishView.vue'), meta: { auth: true } },
  { path: 'tasks/:taskId(\\d+)', name: 'task-detail', component: () => import('@/views/task/TaskDetailView.vue') },
  { path: 'tasks/:taskId(\\d+)/candidates', name: 'task-candidates', component: () => import('@/views/task/TaskDetailView.vue'), meta: { auth: true } },
  { path: 'tasks/:taskId(\\d+)/repost', name: 'task-repost', component: () => import('@/views/task/TaskPublishView.vue'), meta: { auth: true } },
  { path: 'workspace', redirect: { name: 'my-tasks' } },
  { path: 'workspace/tasks', alias: '/tasks/mine', name: 'my-tasks', component: myTasks, meta: { auth: true } },
  { path: 'workspace/tasks/:taskId(\\d+)', alias: '/tasks/mine/:taskId(\\d+)', redirect: to => ({ name: 'task-detail', params: { taskId: to.params.taskId }, query: to.query }) },
  {
    path: 'workspace/fulfillments', name: 'my-fulfillments',
    redirect: to => ({ name: 'my-tasks', query: { ...to.query, board: 'history' } })
  },
  {
    path: 'workspace/applications', name: 'task-applications',
    redirect: to => ({ name: 'my-tasks', query: { ...to.query, board: 'applications' } })
  },
  {
    path: 'workspace/drafts', name: 'task-drafts',
    redirect: to => ({ name: 'my-tasks', query: { ...to.query, board: 'drafts' } })
  },
  { path: 'workspace/drafts/:draftId(\\d+)', name: 'task-draft-edit', component: () => import('@/views/task/TaskPublishView.vue'), meta: { auth: true } },
  { path: 'fulfillments/:fulfillmentId(\\d+)', name: 'fulfillment-detail', component: () => import('@/views/task/FulfillmentDetailView.vue'), meta: { auth: true } },
  { path: 'fulfillments/:fulfillmentId(\\d+)/review', name: 'fulfillment-review', component: () => import('@/views/task/FulfillmentReviewView.vue'), meta: { auth: true } },
  { path: 'disputes/:disputeId(\\d+)', name: 'dispute-detail', component: () => import('@/views/task/DisputeDetailView.vue'), meta: { auth: true } }
]

export default routes
