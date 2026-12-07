<script setup lang="ts">
import { watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useSessionStore } from '@/stores/session'
import { useInboxStore } from '@/stores/inbox'
import { useChatConnection } from '@/stores/chat-connection'
import { useNotificationStore } from '@/stores/notification'
import { useAction } from '@/composables/useRequest'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const inbox = useInboxStore()
const notifications = useNotificationStore()
const chat = useChatConnection()
watch(() => session.identity ? session.sessionVersion : undefined, (version, _, onCleanup) => {
  if (version === undefined) return
  notifications.connect()
  chat.connect()
  onCleanup(() => {
    notifications.stop()
    chat.stop()
  })
}, { immediate: true })
const { busy, run } = useAction()
const publicLinks = [['home', '发现'], ['tasks', '任务大厅'], ['posts', '社区']]
const memberLinks = [['my-tasks', '工作台'], ['notifications', '通知'], ['conversations', '私聊'], ['reports', '举报'], ['account', '账户']]

async function logout() {
  if (await run(session.logout, '已退出登录')) await router.push('/')
}
</script>

<template>
  <el-container direction="vertical">
    <header class="app-header">
      <div class="app-header-inner">
        <router-link class="brand" to="/">CampusBridge</router-link>
        <nav class="nav-links" aria-label="主导航">
          <template v-for="[name, label] in publicLinks" :key="name">
            <router-link v-if="router.hasRoute(name)" :to="{ name }">{{ label }}</router-link>
          </template>
        </nav>
        <nav class="nav-links account-nav" aria-label="个人导航">
          <template v-if="session.identity">
            <template v-for="[name, label] in memberLinks" :key="name">
              <router-link v-if="router.hasRoute(name)" :to="{ name }">
                <el-badge v-if="name === 'notifications' || name === 'conversations'" :value="name === 'notifications' ? inbox.notifications : inbox.messages" :show-zero="false">
                  {{ label }}
                </el-badge>
                <template v-else>{{ label }}</template>
              </router-link>
            </template>
            <router-link v-if="session.isAdmin && router.hasRoute('admin-dashboard')" :to="{ name: 'admin-dashboard' }">管理端</router-link>
            <el-button link :loading="busy" @click="logout">退出</el-button>
          </template>
          <router-link v-else-if="router.hasRoute('login') && route.name !== 'login'" :to="{ name: 'login', query: { redirect: route.fullPath } }">登录</router-link>
        </nav>
      </div>
    </header>
    <el-main class="app-main"><router-view :key="route.meta.auth ? session.sessionVersion : undefined" /></el-main>
  </el-container>
</template>
