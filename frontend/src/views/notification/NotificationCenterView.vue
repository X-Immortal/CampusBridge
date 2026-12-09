<script setup lang="ts">
import { ElMessageBox } from 'element-plus'
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { RouteLocationRaw } from 'vue-router'
import {
  ArrowRight, Bell, CheckCheck, ClipboardList, MailOpen,
  MessageSquare, Search, ShieldAlert, Trash2, Users
} from '@lucide/vue'
import { deleteNotification, listNotifications, markAllNotificationsRead, markNotificationRead } from '@/api/notification'
import type { Schema } from '@/api/types'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import { useAction, useRequest } from '@/composables/useRequest'
import { useNotificationStore } from '@/stores/notification'
import { useInboxStore } from '@/stores/inbox'

type Notification = Schema<'NotificationView'>
type NotificationType = NonNullable<Notification['type']>
type GroupKey = 'all' | 'task' | 'community' | 'social' | 'system'

const router = useRouter()
const store = useNotificationStore()
const inbox = useInboxStore()
const route = useRoute()
const page = computed({
  get: () => Math.max(1, Math.floor(Number(route.query.page) || 1)),
  set: value => { void router.replace({ query: { ...route.query, page: value > 1 ? value : undefined } }) }
})
const submittedKeyword = computed(() => typeof route.query.q === 'string' ? route.query.q : '')
const keyword = ref(submittedKeyword.value)
const activeGroup = computed<GroupKey>(() => ['task', 'community', 'social', 'system'].includes(String(route.query.group)) ? route.query.group as GroupKey : 'all')
const unreadOnly = computed(() => route.query.unread === '1')
watch(submittedKeyword, value => { keyword.value = value })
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

const groupTabs: { key: GroupKey; label: string; icon: typeof Bell }[] = [
  { key: 'all', label: '全部通知', icon: Bell },
  { key: 'task', label: '任务进展', icon: ClipboardList },
  { key: 'community', label: '帖子互动', icon: MessageSquare },
  { key: 'social', label: '关注动态', icon: Users },
  { key: 'system', label: '审核与系统', icon: ShieldAlert }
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
  void router.replace({ query: { ...route.query, q: keyword.value.trim() || undefined, page: undefined } })
}
function clearSearch() {
  keyword.value = ''
  submitSearch()
}
function toggleUnreadOnly() {
  void router.replace({ query: { ...route.query, unread: unreadOnly.value ? undefined : '1', page: undefined } })
}
function selectGroup(next: GroupKey) {
  void router.replace({ query: { ...route.query, group: next === 'all' ? undefined : next, page: undefined } })
}
function actionLabel(type: Notification['relatedType']) {
  const labels = { USER: '查看主页', VERIFICATION: '查看审核结果', POST: '查看讨论', TASK: '查看任务', FULFILLMENT: '查看任务进展', DISPUTE: '查看争议进展', REPORT: '查看处理结果', REVIEW: '查看评价', CONTENT_REVIEW: '查看审核结果' }
  return type ? labels[type] : '查看详情'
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
  if (activeGroup.value !== 'all' || submittedKeyword.value) {
    const confirmed = await ElMessageBox.confirm('包括其他分类和搜索结果之外的未读通知。', '将所有通知标为已读？', { confirmButtonText: '全部标为已读', cancelButtonText: '取消' }).then(() => true, () => false)
    if (!confirmed) return
  }
  await run(async () => {
    await markAllNotificationsRead()
    if (page.value === 1) await reload()
    else page.value = 1
    void inbox.refreshNotifications().catch(() => {})
  }, '全部通知已标为已读')
}

async function remove(notice: Notification) {
  if (!notice.id) return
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
  <section class="inbox-shell workspace-layout">
    <h1 class="sr-only">通知中心</h1>
    <aside class="browse-rail inbox-rail" aria-label="通知分类">
      <div class="side-panel-rail side-nav">
        <nav class="side-nav__section" role="tablist" aria-label="消息分类">
          <button
            v-for="tab in groupTabs"
            :key="tab.key"
            type="button"
            role="tab"
            class="side-nav__item"
            :aria-selected="activeGroup === tab.key"
            :aria-pressed="activeGroup === tab.key"
            @click="selectGroup(tab.key)"
          >
            <component :is="tab.icon" :size="16" aria-hidden="true" />
            <span>{{ tab.label }}</span>
          </button>
        </nav>
      </div>
    </aside>

    <div class="stack inbox-main">
      <div v-if="store.status === 'disconnected'" class="status-banner status-banner--warning">
        <span>消息推送连接已断开</span>
        <el-button link type="primary" size="small" @click="store.connect()">重新连接</el-button>
      </div>

      <header class="notice-toolbar">
        <div class="actions">
          <button
            type="button"
            class="filter-chip tabular"
            :class="{ 'is-active': unreadOnly }"
            :aria-pressed="unreadOnly"
            @click="toggleUnreadOnly"
          >
            <MailOpen :size="13" aria-hidden="true" />
            仅看未读
          </button>

          <button
            type="button"
            class="quiet-control notice-readall"
            :disabled="!inbox.notifications || busy"
            @click="readAll"
          >
            <CheckCheck :size="14" aria-hidden="true" />
            所有通知标为已读
          </button>
        </div>

        <form class="notice-search" @submit.prevent="submitSearch">
          <el-input v-model="keyword" size="small" aria-label="搜索通知" placeholder="搜索通知…" clearable @clear="clearSearch">
            <template #prefix><Search :size="14" aria-hidden="true" /></template>
          </el-input>
        </form>
      </header>

      <section class="paper-list">
        <LoadState :loading="loading && !data" :error="error" :empty="!data?.items?.length" empty-text="暂无通知" @retry="reload">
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
                {{ actionLabel(notice.relatedType) }}
                <ArrowRight :size="13" aria-hidden="true" />
              </router-link>
              <span v-else />
              <div class="actions">
                <el-button v-if="!notice.readAt" link type="primary" size="small" :loading="busy" @click="read(notice)">
                  标为已读
                </el-button>
                <el-popconfirm
                  title="删除这条通知？"
                  confirm-button-text="删除"
                  cancel-button-text="取消"
                  confirm-button-type="danger"
                  @confirm="remove(notice)"
                >
                  <template #reference>
                    <el-button link type="danger" size="small" :disabled="busy">
                      <Trash2 :size="13" style="margin-right: 2px" aria-hidden="true" />
                      删除
                    </el-button>
                  </template>
                </el-popconfirm>
              </div>
            </div>
          </article>
        </LoadState>
      </section>

      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </div>
  </section>
</template>

<style scoped>
.inbox-shell {
  width: min(100%, 1120px);
  margin-inline: auto;
}

.inbox-main {
  min-width: 0;
}

.notice-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 14px;
}

.notice-readall {
  min-height: 29px;
  padding: 3px 10px;
  font-size: var(--font-size-xs);
}

.notice-readall:disabled {
  opacity: 0.5;
}

.notice-search {
  width: 220px;
  max-width: 100%;
}

.notice-row {
  display: grid;
  gap: 6px;
}

.notice-row--unread {
  background: var(--color-surface-subtle);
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
  .inbox-rail .side-nav__section {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .inbox-rail .side-nav__item {
    width: auto;
    padding: 6px 12px;
  }
}
</style>
