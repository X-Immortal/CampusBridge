<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { onScopeDispose, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import type { RouteLocationRaw } from 'vue-router'
import { listNotifications, markAllNotificationsRead, markNotificationRead } from '@/api/notification'
import type { Schema } from '@/api/types'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import { useAction, useRequest } from '@/composables/useRequest'
import { notificationTypes } from '@/constants/inbox'
import { useNotificationStore } from '@/stores/notification'
import { useInboxStore } from '@/stores/inbox'

type Notification = Schema<'NotificationView'>
type NotificationType = NonNullable<Notification['type']>
const router = useRouter()
const store = useNotificationStore()
const inbox = useInboxStore()
const page = ref(1)
const keyword = ref('')
const types = ref<NotificationType[]>([])
const unreadOnly = ref(false)
let filters = { keyword: '', types: [] as NotificationType[], unreadOnly: false }
let refreshTimer: ReturnType<typeof setTimeout> | undefined
const { data, loading, error, load } = useRequest<Awaited<ReturnType<typeof listNotifications>>>()
const { busy, run } = useAction()
const reload = () => load(() => listNotifications({
  ...filters, keyword: filters.keyword || undefined, unreadOnly: filters.unreadOnly || undefined, page: page.value
}))

watch(page, reload, { immediate: true })
watch(() => store.revision, () => {
  clearTimeout(refreshTimer)
  refreshTimer = setTimeout(reload, 150)
})
onScopeDispose(() => clearTimeout(refreshTimer))

function search() {
  filters = { keyword: keyword.value.trim(), types: [...types.value], unreadOnly: unreadOnly.value }
  if (page.value === 1) void reload()
  else page.value = 1
}

function destination(notice: Notification): RouteLocationRaw | undefined {
  const id = notice.relatedId
  if (!id) return
  const targets = {
    USER: { name: 'user-profile', params: { userId: id } },
    VERIFICATION: { name: 'account', query: { section: 'verification' } },
    POST: { name: 'post-detail', params: { postId: id } },
    TASK: { name: 'task-detail', params: { taskId: id } },
    FULFILLMENT: { name: 'fulfillment-detail', params: { fulfillmentId: id } },
    DISPUTE: { name: 'dispute-detail', params: { disputeId: id } },
    REPORT: { name: 'report-decision', params: { reportId: id } },
  }
  const type = notice.relatedType
  if (!type || type === 'REVIEW' || type === 'CONTENT_REVIEW') return
  const target = targets[type]
  return router.hasRoute(target.name) ? target : undefined
}

async function read(notice: Notification) {
  if (!notice.id || notice.readAt) return
  await run(async () => {
    await markNotificationRead(notice.id!)
    const lastOnPage = filters.unreadOnly && data.value?.items?.length === 1 && page.value > 1
    if (lastOnPage) page.value--
    else await reload()
    void inbox.refreshNotifications().catch(() => {})
  })
}

async function readAll() {
  await run(async () => {
    await markAllNotificationsRead()
    if (page.value === 1) await reload()
    else page.value = 1
    void inbox.refreshNotifications().catch(() => {})
  }, '全部通知已标为已读')
}
</script>

<template>
  <section class="stack">
    <header class="page-head">
      <div class="page-head__titles">
        <div class="actions muted mono" style="font-size: var(--font-size-xs)">
          <span
            class="status-dot"
            :class="{
              'status-dot--warn': store.status === 'connecting',
              'status-dot--muted': store.status === 'disconnected'
            }"
            aria-hidden="true"
          />
          <span>{{ store.status === 'connected' ? '实时通知已连' : store.status === 'connecting' ? '实时通知连接中' : '实时通知已断开' }}</span>
          <el-button v-if="store.status === 'disconnected'" link type="primary" @click="store.connect()">重连</el-button>
        </div>
        <h1 class="section-title">通知中心</h1>
      </div>
      <div class="actions">
        <router-link :to="{ name: 'reports' }"><el-button>我的举报</el-button></router-link>
        <el-button type="primary" :disabled="!inbox.notifications" :loading="busy" @click="readAll">全部标为已读</el-button>
      </div>
    </header>
    <el-card>
      <el-form class="actions" @submit.prevent="search">
        <el-input v-model="keyword" aria-label="搜索通知" placeholder="搜索通知内容" clearable style="width: 220px" />
        <el-select v-model="types" multiple collapse-tags aria-label="通知类型" placeholder="全部类型" clearable style="width: 200px">
          <el-option v-for="(label, value) in notificationTypes" :key="value" :label="label" :value="value" />
        </el-select>
        <el-checkbox v-model="unreadOnly">仅未读</el-checkbox>
        <el-button type="primary" native-type="submit">筛选</el-button>
      </el-form>
    </el-card>
    <LoadState :loading="loading && !data" :error="error" :empty="!data?.items?.length" empty-text="暂无通知" @retry="reload">
      <el-card v-for="notice in data?.items" :key="notice.id" shadow="never">
        <div class="stack">
          <div class="actions">
            <strong>{{ notice.title }}</strong>
            <DisplayLabel :labels="notificationTypes" :value="notice.type" />
            <el-tag v-if="!notice.readAt" type="warning">未读</el-tag>
            <time v-if="notice.createdAt" :datetime="notice.createdAt" class="muted">{{ formatDateTime(notice.createdAt) }}</time>
          </div>
          <div class="preserve-lines">{{ notice.content }}</div>
          <div class="actions">
            <router-link v-if="destination(notice)" :to="destination(notice)!">查看相关记录</router-link>
            <el-button v-if="!notice.readAt" link type="primary" :loading="busy" @click="read(notice)">标为已读</el-button>
          </div>
        </div>
      </el-card>
      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </LoadState>
  </section>
</template>
