import { useSessionStore } from '@/stores/session'
import { uuidPattern } from '@/api/uuid'
import type { RouteRecordRaw } from 'vue-router'

const postEditor = () => import('@/views/community/PostPublishView.vue')

export default [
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
    meta: { title: '帖子详情', section: 'discovery', inheritSection: true, layout: 'post' }
  },
  {
    path: `users/:userId(${uuidPattern})`, name: 'user-profile',
    component: () => import('@/views/account/PublicProfileView.vue'),
    props: route => ({ userId: String(route.params.userId).toLowerCase() }),
    meta: {
      title: '个人主页', section: 'account', layout: 'profile',
      resolveTab({ params, query: { tab } }) {
        if (tab === 'tasks' || tab === 'reviews' || tab === 'following' || tab === 'followers') return tab
        const self = useSessionStore().identity?.id === String(params.userId).toLowerCase()
        return self && (tab === 'replied' || tab === 'marked') ? tab : 'posts'
      }
    }
  }
] satisfies RouteRecordRaw[]
