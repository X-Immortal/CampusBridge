<script setup lang="ts">
import { onScopeDispose, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import type { RouteLocationRaw } from 'vue-router'
import { ArrowRight, CheckCheck, Search } from '@lucide/vue'
import { listNotifications, markAllNotificationsRead, markNotificationRead } from '@/api/notification'
import type { Schema } from '@/api/types'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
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
  <section class="page-narrow stack">
    <div class="view-toolbar">
      <div class="view-toolbar__left">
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
          <span>{{ store.status === 'connected' ? '实时连接' : store.status === 'connecting' ? '连接中' : '已断开' }}</span>
          <el-button v-if="store.status === 'disconnected'" link type="primary" size="small" @click="store.connect()">重连</el-button>
        </div>
      </div>
      <div class="actions">
        <router-link :to="{ name: 'reports' }"><el-button size="small">我的举报</el-button></router-link>
        <el-button type="primary" size="small" :disabled="!inbox.notifications" :loading="busy" @click="readAll">
          <CheckCheck :size="14" style="margin-right: 4px" aria-hidden="true" />
          全部已读
        </el-button>
      </div>
    </div>

    <section class="paper-list">
      <div class="paper-list__head">
        <div class="tab-strip" role="tablist" aria-label="已读状态筛选">
          <button type="button" role="tab" class="tab-strip__btn" :class="{ 'is-active': !unreadOnly }" @click="setUnreadOnly(false)">
            全部
          </button>
          <button type="button" role="tab" class="tab-strip__btn" :class="{ 'is-active': unreadOnly }" @click="setUnreadOnly(true)">
            未读
          </button>
        </div>

        <div class="notice-filters">
          <form class="notice-search" @submit.prevent="submitSearch">
            <el-input v-model="keyword" size="small" aria-label="搜索通知" placeholder="搜索通知…" clearable @clear="clearSearch">
              <template #prefix><Search :size="14" aria-hidden="true" /></template>
            </el-input>
          </form>
          <el-select
            v-model="types"
            size="small"
            multiple
            collapse-tags
            aria-label="通知类型"
            placeholder="全部类型"
            clearable
            style="width: 176px"
            @change="page = 1"
          >
            <el-option v-for="(label, value) in notificationTypes" :key="value" :label="label" :value="value" />
          </el-select>
        </div>
      </div>

      <LoadState :loading="loading && !data" :error="error" :empty="!data?.items?.length" empty-text="当前没有匹配的通知" @retry="reload">
        <article
          v-for="notice in data?.items"
          :key="notice.id"
          class="paper-list__row notice-row"
          :class="{ 'notice-row--unread': !notice.readAt }"
        >
          <div class="notice-row__top">
            <div class="actions">
              <span v-if="!notice.readAt" class="unread-dot" aria-label="未读" />
              <strong class="notice-row__title">{{ notice.title }}</strong>
              <span v-if="notice.type" class="notice-row__type">{{ notificationTypes[notice.type] ?? notice.type }}</span>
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
          <p class="preserve-lines notice-row__content">{{ notice.content }}</p>
          <div class="notice-row__foot">
            <router-link v-if="destination(notice)" class="action-link" :to="destination(notice)!">
              查看相关记录
              <ArrowRight :size="13" aria-hidden="true" />
            </router-link>
            <el-button v-if="!notice.readAt" link type="primary" size="small" :loading="busy" @click="read(notice)">
              标为已读
            </el-button>
          </div>
        </article>
      </LoadState>
    </section>

    <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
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
  width: 190px;
  max-width: 100%;
}

.notice-row {
  display: grid;
  gap: 6px;
}

.notice-row--unread {
  background: var(--color-brand-soft);
}

.notice-row__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.unread-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--color-brand);
  flex-shrink: 0;
}

:root[data-style='retro'] .unread-dot {
  border-radius: 1px;
}

.notice-row__title {
  font-size: var(--font-size-base);
  color: var(--color-text);
}

.notice-row__type {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.notice-row__content {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.6;
}

.notice-row__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-top: 2px;
}
</style>
