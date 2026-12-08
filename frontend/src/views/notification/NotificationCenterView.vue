<script setup lang="ts">
import { onScopeDispose, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import type { RouteLocationRaw } from 'vue-router'
import { ArrowRight, CheckCheck, Search } from '@lucide/vue'
import { listNotifications, markAllNotificationsRead, markNotificationRead } from '@/api/notification'
import type { Schema } from '@/api/types'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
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
const submittedKeyword = ref('')
const types = ref<NotificationType[]>([])
const unreadOnly = ref(false)
let refreshTimer: ReturnType<typeof setTimeout> | undefined
const { data, loading, error, load } = useRequest<Awaited<ReturnType<typeof listNotifications>>>()
const { busy, run } = useAction()
const reload = () => load(() => listNotifications({
  keyword: submittedKeyword.value || undefined,
  types: types.value.length ? types.value : undefined,
  unreadOnly: unreadOnly.value || undefined,
  page: page.value
}))

watch([page, submittedKeyword, unreadOnly, types], reload, { immediate: true, deep: true })
watch(() => store.revision, () => {
  clearTimeout(refreshTimer)
  refreshTimer = setTimeout(reload, 150)
})
onScopeDispose(() => clearTimeout(refreshTimer))

function submitSearch() {
  submittedKeyword.value = keyword.value.trim()
  page.value = 1
}

function clearSearch() {
  keyword.value = ''
  submittedKeyword.value = ''
  page.value = 1
}

function setUnreadOnly(next: boolean) {
  if (unreadOnly.value === next) return
  unreadOnly.value = next
  page.value = 1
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
    const lastOnPage = unreadOnly.value && data.value?.items?.length === 1 && page.value > 1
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
        <h1 class="section-title">通知中心</h1>
        <div class="notice-conn">
          <span
            class="status-dot"
            :class="{
              'status-dot--warn': store.status === 'connecting',
              'status-dot--muted': store.status === 'disconnected'
            }"
            aria-hidden="true"
          />
          <span>{{ store.status === 'connected' ? '实时推送已连接' : store.status === 'connecting' ? '正在连接实时推送' : '实时推送已断开' }}</span>
          <el-button v-if="store.status === 'disconnected'" link type="primary" size="small" @click="store.connect()">重新连接</el-button>
        </div>
      </div>
      <div class="actions">
        <router-link :to="{ name: 'reports' }"><el-button>我的举报</el-button></router-link>
        <el-button type="primary" :disabled="!inbox.notifications" :loading="busy" @click="readAll">
          <CheckCheck :size="15" style="margin-right: 4px" aria-hidden="true" />
          全部标为已读
        </el-button>
      </div>
    </header>

    <div class="surface-bar">
      <div class="segment-group" role="tablist" aria-label="已读状态筛选">
        <button type="button" role="tab" class="segment-btn" :class="{ 'is-active': !unreadOnly }" @click="setUnreadOnly(false)">
          全部通知
        </button>
        <button type="button" role="tab" class="segment-btn" :class="{ 'is-active': unreadOnly }" @click="setUnreadOnly(true)">
          仅看未读
        </button>
      </div>

      <div class="notice-filters">
        <form class="notice-search" @submit.prevent="submitSearch">
          <el-input v-model="keyword" size="small" aria-label="搜索通知" placeholder="搜索通知内容，回车确认" clearable @clear="clearSearch">
            <template #prefix><Search :size="14" aria-hidden="true" /></template>
          </el-input>
        </form>
        <el-select
          v-model="types"
          size="small"
          multiple
          collapse-tags
          aria-label="通知类型"
          placeholder="全部通知类型"
          clearable
          style="width: 196px"
          @change="page = 1"
        >
          <el-option v-for="(label, value) in notificationTypes" :key="value" :label="label" :value="value" />
        </el-select>
      </div>
    </div>

    <LoadState :loading="loading && !data" :error="error" :empty="!data?.items?.length" empty-text="当前没有匹配的通知" @retry="reload">
      <div class="notice-list">
        <article
          v-for="notice in data?.items"
          :key="notice.id"
          class="notice-card"
          :class="{ 'notice-card--unread': !notice.readAt }"
        >
          <div class="notice-card__top">
            <div class="actions">
              <span v-if="!notice.readAt" class="unread-dot" aria-label="未读" />
              <strong class="notice-card__title">{{ notice.title }}</strong>
              <DisplayLabel :labels="notificationTypes" :value="notice.type" tone="neutral" :dot="false" />
            </div>
            <time
              v-if="notice.createdAt"
              :datetime="notice.createdAt"
              :title="formatDateTime(notice.createdAt)"
              class="muted tabular"
            >
              {{ formatRelativeTime(notice.createdAt) }}
            </time>
          </div>
          <p class="preserve-lines notice-card__content">{{ notice.content }}</p>
          <div class="notice-card__foot">
            <router-link v-if="destination(notice)" class="action-link" :to="destination(notice)!">
              查看相关记录
              <ArrowRight :size="13" aria-hidden="true" />
            </router-link>
            <el-button v-if="!notice.readAt" link type="primary" size="small" :loading="busy" @click="read(notice)">
              标为已读
            </el-button>
          </div>
        </article>
      </div>
      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </LoadState>
  </section>
</template>

<style scoped>
.notice-conn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.notice-filters {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.notice-search {
  width: 210px;
  max-width: 100%;
}

.notice-list {
  display: grid;
  gap: 10px;
}

.notice-card {
  display: grid;
  gap: 8px;
  padding: 16px 20px;
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
}

.notice-card--unread {
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
}

:root[data-style='retro'] .notice-card--unread {
  border-color: var(--color-border-ink);
}

.notice-card__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.unread-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--color-brand);
  flex-shrink: 0;
}

:root[data-style='retro'] .unread-dot {
  border-radius: 1px;
}

.notice-card__title {
  font-size: var(--font-size-base);
  color: var(--color-text);
}

.notice-card__content {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.65;
}

.notice-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-top: 8px;
  border-top: 1px solid var(--color-border-soft);
}
</style>
