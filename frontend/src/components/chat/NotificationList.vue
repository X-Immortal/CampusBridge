<script setup lang="ts">
import { announceChange, refreshOnChange } from '@/composables/tabChanges'
import { useBrowsing } from '@/stores/browsing'
import { computed, nextTick, ref, watch } from 'vue'
import { Search } from '@lucide/vue'
import { followUser } from '@/api/account'
import { useRoute, useRouter } from 'vue-router'
import type { RouteLocationRaw } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { taskNoticeDestination } from '@/composables/task/taskOverview'
import { deleteNotification, listNotifications, markNotificationRead } from '@/api/notification'
import type { Schema } from '@/api/types'
import { useAction, useRequest } from '@/composables/useRequest'
import { useNotificationStore } from '@/stores/notification'
import { useNotificationVisitStore } from '@/stores/notification-visit'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import NotificationItem from '@/components/chat/NotificationItem.vue'

type Notification = Schema<'NotificationView'>
const categoryFilters = { task: 'TASK', social: 'SOCIAL', system: 'SYSTEM' } as const

const props = defineProps<{ category: keyof typeof categoryFilters | 'all'; title: string; keyword: string }>()
const search = defineModel<string>('search', { required: true })
const emit = defineEmits<{ filter: [query: string] }>()
const route = useRoute()
const router = useRouter()
const browsing = useBrowsing()
const notifications = useNotificationStore()
const visit = useNotificationVisitStore()

const noticeScroll = ref<HTMLElement>()
let restoreTop = visit.openList(Number(router.options.history.state.position))
const channelPage = computed({
  get: () => Math.max(1, Math.floor(Number(route.query.page) || 1)),
  set: value => { void router.replace({ query: { ...route.query, page: value > 1 ? value : undefined } }) }
})

const noticeFeed = useRequest<Awaited<ReturnType<typeof listNotifications>>>()
const { busy, run } = useAction()

async function reloadChannel() {
  await noticeFeed.load(() => listNotifications({
    category: props.category === 'all' ? undefined : categoryFilters[props.category],
    keyword: props.keyword || undefined,
    page: channelPage.value, size: 20
  }))
  if (restoreTop && !noticeFeed.loading.value && !noticeFeed.error.value) {
    await nextTick()
    noticeScroll.value?.scrollTo(0, restoreTop)
    restoreTop = 0
  }
  if (route.name === 'message-notifications' && !noticeFeed.error.value && !noticeFeed.loading.value
    && channelPage.value > 1 && !channelNotices.value.length) {
    channelPage.value = Math.max(1, Math.ceil((noticeFeed.data.value?.total ?? 0) / 20))
  }
}

const channelNotices = computed(() => noticeFeed.data.value?.items ?? [])
refreshOnChange(change => change.kind === 'follow' &&
  channelNotices.value.some(row => row.actor?.id === change.userId), () => reloadChannel())

watch([channelPage, () => props.category, () => props.keyword], () => {
  noticeScroll.value?.scrollTo(0, 0)
  void reloadChannel()
}, { immediate: true })
watch(() => notifications.revision, reloadChannel)

async function readNotice(notice: Notification, reply = false) {
  if (!notice.id || busy.value) return
  const target = destination(notice, reply)
  const opened = target && browsing.openTab(target)
  const origin = route.fullPath
  const ok = await run(async () => {
    if (visit.needsRead(notice)) {
      await markNotificationRead(notice.id!)
      notifications.synchronize()
    }
    visit.dismiss(notice.id!)
  })
  if (ok && target && !opened && route.fullPath === origin) {
    visit.rememberList(Number(router.options.history.state.position), noticeScroll.value?.scrollTop ?? 0)
    await router.push(target)
  }
}

async function follow(notice: Notification) {
  const actorId = notice.actor?.id
  if (!actorId || !notice.actor?.canFollow) return
  await run(async () => {
    await followUser(actorId)
    announceChange({ kind: 'follow', userId: actorId, following: true })
    if (notice.id && visit.needsRead(notice)) await markNotificationRead(notice.id)
    if (notice.id) visit.dismiss(notice.id)
  })
  notifications.synchronize()
}

async function removeNotice(id: number) {
  const confirmed = await ElMessageBox.confirm('删除这条通知？相关记录会保留。', '删除通知', {
    confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning'
  }).then(() => true, () => false)
  if (!confirmed) return
  await run(async () => {
    await deleteNotification(id)
    visit.dismiss(id)
    notifications.synchronize()
  }, '通知已删除')
}

function destination(notice: Notification, reply = false): RouteLocationRaw | undefined {
  if (notice.targetUnavailable || ['WELCOME', 'ACCOUNT_ENABLED', 'ACCOUNT_DISABLED'].includes(notice.type ?? '')) return
  const id = notice.relatedId
  const type = notice.relatedType
  if (!id || !type || type === 'REVIEW' || type === 'CONTENT_REVIEW') return undefined
  if (type === 'TASK') return taskNoticeDestination(notice)
  const targets = {
    USER: { name: 'user-profile', params: { userId: id } },
    VERIFICATION: { name: 'account', query: { section: 'verification' } },
    POST: {
      name: 'post-detail', params: { postId: id },
      query: { reply: notice.reply?.id, compose: reply && notice.reply?.canReply ? '1' : undefined },
      hash: notice.type === 'CONTENT_REVIEWED' ? '' : '#post-replies'
    },
    DISPUTE: { name: 'dispute-detail', params: { disputeId: id } },
    REPORT: { name: 'report-decision', params: { reportId: id } }
  } as const
  const target = targets[type]
  return router.hasRoute(target.name) ? target : undefined
}
</script>

<template>
  <div class="notice-flow">
    <form class="notice-filters" @submit.prevent="emit('filter', search.trim())">
      <h1>{{ title }}</h1>
      <el-input
        v-model="search" maxlength="100" placeholder="搜索通知" aria-label="搜索通知"
        clearable @clear="emit('filter', '')"
      >
        <template #prefix>
          <button type="submit" class="notice-search" aria-label="搜索通知"><Search :size="15" /></button>
        </template>
      </el-input>
    </form>

    <div ref="noticeScroll" class="notice-flow__scroll">
      <LoadState skeleton="people"
        :loading="noticeFeed.loading.value && !noticeFeed.data.value"
        :error="noticeFeed.error.value"
        :empty="!channelNotices.length"
        illustration="letter"
        :empty-text="keyword ? '没有符合条件的通知' : '还没有通知'"
        @retry="reloadChannel"
      >
        <NotificationItem
          v-for="notice in channelNotices" :key="notice.id" :notice="notice"
          :busy="busy" :has-target="!!destination(notice)"
          :highlighted="visit.highlighted(notice)"
          @open="readNotice(notice, $event)" @follow="follow(notice)" @remove="removeNotice"
        />
      </LoadState>
    </div>

    <PagePagination v-model="channelPage" :total="noticeFeed.data.value?.total" :size="noticeFeed.data.value?.size" />
  </div>
</template>

<style scoped>
.notice-flow { display: flex; flex-direction: column; min-height: 0; min-width: 0; }
.notice-filters {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 18px 28px;
  border-bottom: 1px solid var(--color-divider);
}
.notice-filters h1 { margin: 0 auto 0 0; font-size: 1.13rem; font-weight: 650; white-space: nowrap; }
.notice-filters .el-input { max-width: 216px; min-width: 0; flex: 1; font-size: .82rem; }
.notice-filters :deep(.el-input__wrapper) { border-radius: 8px; background: #f4f5f9; }
.notice-filters :deep(.el-input__wrapper:not(.is-focus)) { box-shadow: none; }
.notice-search { display: grid; place-items: center; background: none; border: 0; padding: 0; color: var(--color-text-muted); }
.notice-search:hover { color: var(--color-brand); }
.notice-flow__scroll { flex: 1; min-height: 0; overflow-y: auto; padding-inline: 28px; scrollbar-width: thin; }
.notice-flow__scroll:has(> .load-empty) { display: grid; align-items: center; }
@media (max-width: 780px) {
  .notice-filters { padding: 12px 15px; gap: 12px; }
  .notice-filters h1 { display: none; }
  .notice-filters .el-input { max-width: none; }
  .notice-flow__scroll { padding-inline: 16px; }
}
</style>
