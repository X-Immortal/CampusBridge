import { uuidPattern } from '@/api/uuid'
import type { RouteRecordRaw } from 'vue-router'

const myTasks = () => import('@/views/task/MyTasksView.vue')
const taskEditor = () => import('@/views/task/TaskPublishView.vue')
const taskDetail = () => import('@/views/task/TaskDetailView.vue')

const routes: RouteRecordRaw[] = [
  { path: 'tasks', name: 'tasks', redirect: to => ({ name: 'home', query: { ...to.query, view: 'tasks' } }) },
  {
    path: 'tasks/new', name: 'task-publish',
    component: taskEditor,
    meta: { title: '发布任务', auth: true, section: 'my-tasks', layout: 'task-editor' }
  },
  {
    path: `tasks/:taskId(${uuidPattern})`, name: 'task-detail',
    component: taskDetail,
    meta: { title: '任务详情', section: 'home', inheritSection: true, layout: 'task-detail' }
  },
  {
    path: `tasks/:taskId(${uuidPattern})/candidates`, name: 'task-candidates',
    component: taskDetail,
    meta: { title: '选择接单人', auth: true, section: 'my-tasks', inheritSection: true, layout: 'task-detail' }
  },
  {
    path: `tasks/:taskId(${uuidPattern})/repost`, name: 'task-repost',
    component: taskEditor,
    meta: { title: '再发类似任务', auth: true, section: 'my-tasks', layout: 'task-editor' }
  },
  { path: 'workspace', redirect: { name: 'my-tasks' } },
  {
    path: 'workspace/tasks', alias: '/tasks/mine', name: 'my-tasks',
    component: myTasks,
    meta: { title: '我的任务', auth: true, section: 'my-tasks', layout: 'desk' }
  },
  { path: `workspace/tasks/:taskId(${uuidPattern})`, alias: `/tasks/mine/:taskId(${uuidPattern})`, redirect: to => ({ name: 'task-detail', params: { taskId: to.params.taskId }, query: to.query }) },
  {
    path: 'workspace/applications', name: 'task-applications',
    redirect: to => ({ name: 'my-tasks', query: { ...to.query, board: 'applications' } })
  },
  {
    path: 'workspace/drafts', name: 'task-drafts',
    redirect: to => ({ name: 'my-tasks', query: { ...to.query, board: 'drafts' } })
  },
  {
    path: `workspace/drafts/:draftId(${uuidPattern})`, name: 'task-draft-edit',
    component: taskEditor,
    meta: { title: '编辑草稿', auth: true, section: 'my-tasks', layout: 'task-editor' }
  },
  {
    path: `tasks/:taskId(${uuidPattern})/edit`, name: 'task-edit',
    component: taskEditor,
    meta: { title: '编辑任务', auth: true, section: 'my-tasks', inheritSection: true, layout: 'task-editor' }
  },
  {
    path: `tasks/:taskId(${uuidPattern})/review`, name: 'task-review', children: [], meta: { auth: true },
    beforeEnter: to => ({ name: 'task-detail', params: to.params, query: { ...to.query, focus: 'review' } })
  },
  {
    path: `disputes/:disputeId(${uuidPattern})`, name: 'dispute-detail',
    component: () => import('@/views/task/DisputeDetailView.vue'),
    meta: { title: '平台处理详情', auth: true, section: 'my-tasks', inheritSection: true, layout: 'dispute' }
  }
]

export default routes
