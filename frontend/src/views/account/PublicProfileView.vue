<script setup lang="ts">
import { refreshOnChange } from '@/composables/tabChanges'
import { useBrowsing } from '@/stores/browsing'
import BackLink from '@/components/shared/BackLink.vue'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter, type LocationQuery } from 'vue-router'
import { Bookmark, MessageSquare, Star } from '@lucide/vue'
import { getUserHomepage } from '@/api/account'
import type { Result } from '@/api/types'
import { useSessionStore } from '@/stores/session'
import { profileReviewSummary } from '@/composables/profile'
import { useRequest } from '@/composables/useRequest'
import { usePageTitle } from '@/composables/usePageTitle'
import MyPostsView from '@/views/community/MyPostsView.vue'
import ProfileHeader from '@/components/account/ProfileHeader.vue'
import UnavailableContent from '@/components/shared/UnavailableContent.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PublicPostList from '@/components/account/PublicPostList.vue'
import PublicReviewList from '@/components/account/PublicReviewList.vue'
import PublicTaskList from '@/components/account/PublicTaskList.vue'
import FollowListPanel from '@/components/account/FollowListPanel.vue'

const tabs = [
  { key: 'posts', label: '帖子' },
  { key: 'tasks', label: '任务' },
  { key: 'reviews', label: '合作评价' }
] as const
const privateTabs = [
  { key: 'replied', label: '评论', icon: MessageSquare },
  { key: 'marked', label: '收藏', icon: Bookmark }
] as const
type ProfileTab = (typeof tabs | typeof privateTabs)[number]['key']
type People = 'following' | 'followers'

const props = defineProps<{ userId: number }>()
const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const browsing = useBrowsing()
const { data: profile, loading, error, notFound, load } = useRequest<Result<'getUserHomepage'>>()
usePageTitle(() => profile.value?.nickname)
const isSelf = computed(() => session.identity?.id === props.userId)
const summary = computed(() => profile.value?.reviewSummary && profileReviewSummary(profile.value.reviewSummary))
const people = ref<People>()
const activeTab = computed<ProfileTab>(() => {
  const visible = isSelf.value ? [...tabs, ...privateTabs] : tabs
  return visible.find(item => item.key === route.query.tab)?.key ?? 'posts'
})
const page = computed({
  get: () => {
    const value = Number(route.query.page)
    return Number.isSafeInteger(value) && value > 0 ? value : 1
  },
  set: value => { void router.replace({ query: { ...route.query, page: value > 1 ? value : undefined } }) }
})

function selectTab(tab: ProfileTab) {
  if (tab === activeTab.value) return
  const filters = router.options.history.state.profileFilters as Partial<Record<ProfileTab, LocationQuery>> | undefined
  const { q, tag, status, page } = route.query
  void router.replace({
    query: { tab, ...filters?.[tab] },
    state: { profileFilters: { ...filters, [activeTab.value]: { q, tag, status, page } } }
  })
}

function closePeople() {
  people.value = undefined
  if (route.query.tab === 'following' || route.query.tab === 'followers') {
    void router.replace({ query: { ...route.query, tab: undefined } })
  }
}

const reload = () => load(() => getUserHomepage(props.userId))
refreshOnChange(change => change.kind === 'profile' && isSelf.value ||
  change.kind === 'follow' && (isSelf.value || change.userId === props.userId) ||
  change.kind === 'task' && change.action === 'reviewed', reload)

watch([() => props.userId, () => session.identity?.id], () => {
  profile.value = undefined
  void reload()
}, { immediate: true })

watch([() => props.userId, () => route.query.tab], ([, tab]) => {
  people.value = tab === 'following' || tab === 'followers' ? tab : undefined
}, { immediate: true })
</script>

<template>
  <UnavailableContent v-if="notFound" heading="这位同学的主页暂不可见" />
  <section v-else class="profile-page">
    <BackLink v-if="!browsing.wide && !isSelf" class="profile-back" :fallback="{ name: 'home' }" label="返回发现" />
    <LoadState skeleton="people" :loading="loading && !profile" :error="error" @retry="reload">
      <template v-if="profile">
        <ProfileHeader :user-id="userId" :profile="profile" :is-self="isSelf" @refresh="reload" @people="people = $event" />
        <nav class="profile-tabs" aria-label="主页栏目">
          <button
            v-for="item in tabs" :key="item.key" type="button"
            :aria-pressed="activeTab === item.key" @click="selectTab(item.key)"
          >
            {{ item.label }}
          </button>
          <div v-if="isSelf" class="private-tabs">
            <button
              v-for="item in privateTabs" :key="item.key" type="button"
              :aria-pressed="activeTab === item.key" :aria-label="'我的' + item.label" @click="selectTab(item.key)"
            >
              <component :is="item.icon" :size="15" aria-hidden="true" />
              <span><span class="prefix">我的</span>{{ item.label }}</span>
            </button>
          </div>
          <button v-else-if="activeTab !== 'reviews' && summary?.averageRating" type="button" class="rating tabular" @click="selectTab('reviews')">
            <Star :size="15" fill="currentColor" aria-label="平均评分" />
            <b>{{ summary.averageRating }}</b><span> · {{ summary.reviewCount }} 条评价</span>
          </button>
        </nav>
        <div class="profile-content" :class="{ 'profile-posts': activeTab === 'posts' || activeTab === 'marked' }">
          <MyPostsView
            v-if="isSelf && (activeTab === 'posts' || activeTab === 'marked' || activeTab === 'replied')"
            :key="activeTab" :board="activeTab === 'posts' ? 'mine' : activeTab"
          />
          <PublicPostList v-else-if="activeTab === 'posts'" v-model:page="page" :user-id="userId" />
          <PublicTaskList v-else-if="activeTab === 'tasks'" v-model:page="page" :user-id="userId" />
          <PublicReviewList v-else v-model:page="page" :user-id="userId" :summary="summary" :nickname="profile.nickname" />
        </div>
        <el-dialog
          :model-value="!!people" :title="people === 'followers' ? '粉丝' : '关注'"
          width="min(450px, calc(100% - 28px))" append-to-body destroy-on-close @update:model-value="closePeople"
        >
          <FollowListPanel v-if="people" :user-id="userId" :kind="people" />
        </el-dialog>
      </template>
    </LoadState>
  </section>
</template>

<style scoped>
.profile-page {
  --profile-gutter: 30px;
  border-radius: inherit;
  overflow-wrap: anywhere;
}
.profile-page, .profile-content, .profile-content > :deep(.profile-list) {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
}
.profile-back { align-self: start; margin: 10px 0 0 calc(var(--profile-gutter) - 8px); }
.profile-content { padding: 0 var(--profile-gutter) 16px; }
.profile-tabs, .private-tabs, .profile-tabs button {
  display: flex;
  align-items: center;
}
.profile-tabs {
  gap: 25px;
  padding-inline: var(--profile-gutter);
  border-bottom: 1px solid var(--color-border-soft);
}
.profile-tabs button {
  background: none;
  border: 0;
  padding: 0;
  gap: 5px;
  height: 50px;
  position: relative;
  font: inherit;
  font-size: 14px;
  color: var(--color-text-secondary);
  cursor: pointer;
}
.profile-tabs button:hover, .profile-tabs button[aria-pressed="true"] { color: var(--color-brand); }
.profile-tabs button[aria-pressed="true"] { font-weight: 700; }
.profile-tabs button[aria-pressed="true"]::after {
  content: "";
  position: absolute;
  inset: auto 0 -1px;
  height: 2px;
  background: currentColor;
}
.private-tabs, .profile-tabs .rating { margin-left: auto; gap: 20px; }
.private-tabs button { font-size: 13px; }
.profile-tabs .rating { gap: 4px; color: var(--color-text-muted); font-size: 12px; }
.rating svg { color: var(--color-gold); }
.rating b { font-size: 14px; color: var(--color-text-secondary); }

.profile-posts :deep(.feed-card) { padding: 20px 0 16px; gap: 8px; }
.profile-posts :deep(.feed-card__title) { font-size: 17px; line-height: 1.5; }
.profile-posts :deep(.feed-card__body) { font-size: 14px; line-height: 1.75; }
.profile-posts :deep(.feed-card__foot) { padding-top: 4px; }
.profile-content :deep(.load-empty) { flex: 1; display: grid; place-items: center; min-height: 160px; padding: 0 0 28px; }
@media (max-width: 800px) {
  .profile-page { --profile-gutter: 20px; }
  .profile-tabs, .private-tabs { gap: 17px; }
}
@media (max-width: 570px) {
  .profile-page { --profile-gutter: 14px; }
  .profile-tabs, .private-tabs { gap: 13px; }
  .profile-tabs button { height: 45px; font-size: 13px; }
  .profile-posts :deep(.feed-card__title) { font-size: 16px; }
  .profile-posts :deep(.feed-card__body) { font-size: 13px; -webkit-line-clamp: 3; }
  .prefix { display: none; }
}
@media (max-width: 375px) {
  .private-tabs svg, .rating span { display: none; }
  .profile-tabs { gap: 10px; }
}
</style>
