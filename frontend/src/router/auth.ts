import type { RouteRecordRaw } from 'vue-router'
import AuthLayout from '@/layouts/AuthLayout.vue'

const authView = () => import('@/views/account/AuthView.vue')

export const authRoutes: RouteRecordRaw[] = [
  {
    path: '/login',
    component: AuthLayout,
    children: [{ path: '', name: 'login', meta: { title: '登录' }, component: authView, props: { mode: 'login' } }]
  },
  {
    path: '/register',
    component: AuthLayout,
    children: [{ path: '', name: 'register', meta: { title: '注册账号' }, component: authView, props: { mode: 'register' } }]
  },
  {
    path: '/reset-password',
    component: AuthLayout,
    children: [{ path: '', name: 'reset-password', meta: { title: '重置密码' }, component: authView, props: { mode: 'reset' } }]
  }
]
