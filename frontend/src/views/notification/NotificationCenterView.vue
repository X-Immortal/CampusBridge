<script setup lang="ts">
import { onScopeDispose, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import type { RouteLocationRaw } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ArrowRight, Bell, CheckCheck, MailOpen, Search, Trash2 } from '@lucide/vue'
import { deleteNotification, listNotifications, markAllNotificationsRead, markNotificationRead } from '@/api/notification'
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
type GroupKey = 'all' | 'task' | 'community' | 'social' | 'system'

const router = useRouter()
const store = useNotificationStore()
const inbox = useInboxStore()
const page = ref(1)
const keyword = ref('')
const submittedKeyword = ref('')
const activeGroup = ref<GroupKey>('all')
const unreadOnly = ref(false)
let refreshTimer: ReturnType<typeof setTimeout> | undefined

const groupTypeMap: Record<Exclude<GroupKey, 'all'>, NotificationType[]> = {
  task: [
    'DIRECT_ACCEPTED', 'APPLICATION_CREATED', 'APPLICATION_ACCEPTED', 'APPLICATION_REJECTED',
    'PROOF_SUBMITTED', 'COMPLETION_CONFIRMED', 'COMPLETION_REJECTED',
    'CONFIRMATION_TIMEOUT_REMINDER', 'CONFIRMATION_TIMEOUT_COMPLETED',
    'OPEN_TIMEOUT_REMINDER', 'OPEN_TIMEOUT_CANCELLED',
    'PROVIDER_WITHDRAWN', 'FULFILLMENT_COMPLETED', 'DISPUTE_OPENED', 'DISPUTE_RESOLVED', 'REVIEW_RECEIVED'
  ],
  community: ['POST_REPLY', 'REPLY_PINNED'],
  social: ['USER_FOLLOWED'],
  system: ['CONTENT_REVIEWED', 'REPORT_RESOLVED', 'VERIFICATION_REVIEWED', 'ACCOUNT_DISABLED', 'ACCOUNT_ENABLED', 'WELCOME']
}

const groupTabs: { key: GroupKey; label: string }[] = [
  { key: 'all', label: '全部分类' },
  { key: 'task', label: '任务与履约' },
  { key: 'community', label: '帖子互动' },
  { key: 'social', label: '关注动态' },
  { key: 'system', label: '审核与系统' }
]

const { data, loading, error, load } = useRequest<Awaited<ReturnType<typeof listNotifications>>>()
const { busy, run } = useAction()
const reload = () => load(() => listNotifications({
  keyword: submittedKeyword.value || undefined,
  types: activeGroup.value === 'all' ? undefined : groupTypeMap[activeGroup.value],
  unreadOnly: unreadOnly.value || undefined,
  page: page.value
}))

watch([page, submittedKeyword, unreadOnly, activeGroup], reload, { immediate: true })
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

function selectGroup(next: GroupKey) {
  if (activeGroup.value === next) return
  activeGroup.value = next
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
    REPORT: { name: 'report-decision', params: { reportId: id } }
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

async function remove(notice: Notification) {
  if (!notice.id) return
  const confirmed = await ElMessageBox.confirm('删除后该条通知将不再显示。', '删除通知', {
    type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消'
  }).then(() => true, () => false)
  if (!confirmed) return
  const id = notice.id
  await run(async () => {
    await deleteNotification(id)
    const lastOnPage = data.value?.items?.length === 1 && page.value > 1
    if (lastOnPage) page.value--
    else await reload()
    void inbox.refreshNotifications().catch(() => {})
  }, '通知已删除')
}
</script>

<template>
  <section class="page-detail">
    <div class="workspace-layout">
      <aside class="browse-rail notice-rail" aria-label="通知筛选">
        <div class="side-panel-rail side-nav">
          <div class="side-nav__section">
            <h2 class="side-nav__label">阅读状态</h2>
            <button type="button" class="side-nav__item" :aria-pressed="!unreadOnly" @click="setUnreadOnly(false)">
              <Bell :size="15" aria-hidden="true" />
              <span>全部通知</span>
            </button>
            <button type="button" class="side-nav__item" :aria-pressed="unreadOnly" @click="setUnreadOnly(true)">
              <MailOpen :size="15" aria-hidden="true" />
              <span>仅看未读</span>
              <span v-if="inbox.notifications" class="rail-badge tabular">{{ inbox.notifications > 99 ? '99+' : inbox.notifications }}</span>
            </button>
          </div>

          <div class="side-nav__section">
            <h2 class="side-nav__label">消息分类</h2>
            <button
              v-for="tab in groupTabs"
              :key="tab.key"
              type="button"
              class="side-nav__item"
              :aria-pressed="activeGroup === tab.key"
              @click="selectGroup(tab.key)"
            >
              <span>{{ tab.label }}</span>
            </button>
          </div>
        </div>

        <div class="paper-surface notice-rail__status">
          <div class="notice-conn">
            <span
              class="status-dot"
              :class="{
                'status-dot--warn': store.status === 'connecting',
                'status-dot--muted': store.status === 'disconnected'
              }"
              aria-hidden="true"
            />
            <span>{{ store.status === 'connected' ? '实时推送正常' : store.status === 'connecting' ? '正在重连…' : '实时连接已断开' }}</span>
            <el-button v-if="store.status === 'disconnected'" link type="primary" size="small" @click="store.connect()">重连</el-button>
          </div>
          <button
            type="button"
            class="quiet-control notice-rail__readall"
            :disabled="!inbox.notifications || busy"
            @click="readAll"
          >
            <CheckCheck :size="14" aria-hidden="true" />
            全部标为已读
          </button>
        </div>
      </aside>

      <div class="browse-main stack">
        <header class="notice-head">
          <div class="notice-head__title">
            <h1 class="section-title">通知中心</h1>
            <span v-if="data?.total !== undefined" class="muted tabular notice-head__count">共 {{ data.total }} 条</span>
          </div>
          <form class="notice-search" @submit.prevent="submitSearch">
            <el-input v-model="keyword" size="small" aria-label="搜索通知" placeholder="搜索通知标题或正文…" clearable @clear="clearSearch">
              <template #prefix><Search :size="14" aria-hidden="true" /></template>
            </el-input>
          </form>
        </header>

        <section class="paper-list">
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
                <router-link v-if="destination(notice)" class="action-link" :to="destination(notice)!" @click="void read(notice)">
                  查看相关记录
                  <ArrowRight :size="13" aria-hidden="true" />
                </router-link>
                <span v-else />
                <div class="actions">
                  <el-button v-if="!notice.readAt" link type="primary" size="small" :loading="busy" @click="read(notice)">
                    标为已读
                  </el-button>
                  <el-button link type="danger" size="small" :disabled="busy" @click="remove(notice)">
                    <Trash2 :size="13" style="margin-right: 2px" aria-hidden="true" />
                    删除
                  </el-button>
                </div>
              </div>
            </article>
          </LoadState>
        </section>

        <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
      </div>
    </div>
  </section>
</template>

<style scoped>
.rail-badge {
  margin-left: auto;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: var(--radius-badge);
  background: var(--color-brand);
  color: var(--color-text-on-primary);
  font-size: 0.7rem;
  font-weight: 700;
}

.notice-rail__status {
  display: grid;
  gap: 10px;
  padding: 12px 14px;
}

.notice-rail__readall {
  width: 100%;
  min-height: 30px;
  font-size: var(--font-size-xs);
}

.notice-rail__readall:disabled {
  opacity: 0.5;
}

.notice-conn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.notice-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 16px;
}

.notice-head__title {
  display: inline-flex;
  align-items: baseline;
  gap: 8px;
}

.notice-head__count {
  font-size: var(--font-size-xs);
}

.notice-search {
  width: 240px;
  max-width: 100%;
}

.notice-row {
  display: grid;
  gap: 6px;
}

.notice-row--unread {
  background: var(--color-surface-subtle);
  box-shadow: inset 3px 0 0 var(--color-brand);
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
  border-radius: var(--radius-dot);
  background: var(--color-brand);
  flex-shrink: 0;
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

@media (max-width: 860px) {
  .notice-rail .side-nav__section {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .notice-rail .side-nav__label {
    width: 100%;
    margin-bottom: 2px;
  }

  .notice-rail .side-nav__item {
    width: auto;
    padding: 6px 10px;
  }
}
</style>
