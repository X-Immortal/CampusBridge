<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useQueryChoice } from '@/composables/useQueryChoice'
import { useRoute, useRouter } from 'vue-router'
import { CalendarCheck, CheckCircle2, Clock3, Flame, PenLine } from '@lucide/vue'
import { checkIn, getPointAccount } from '@/api/account'
import type { Query } from '@/api/types'
import { useSessionStore } from '@/stores/session'
import { useAction } from '@/composables/useRequest'
import { usePostTopics } from '@/composables/postTopics'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'
import ContentFeed from '@/components/discovery/ContentFeed.vue'

const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const { busy, run } = useAction()
const checkedIn = ref(false)
const sortBy = useQueryChoice<NonNullable<Query<'listContent'>['sortBy']>>('sort', ['CREATED_AT', 'DEADLINE'], 'CREATED_AT')
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)
const login = computed(() => ({ name: 'login', query: { redirect: route.fullPath } }))
const { topics, loadTopics } = usePostTopics()
void loadTopics()

const sortItems: { value: NonNullable<Query<'listContent'>['sortBy']>; label: string; icon: typeof Flame }[] = [
  { value: 'CREATED_AT', label: '最新动态', icon: Flame },
  { value: 'DEADLINE', label: '即将截止', icon: Clock3 }
]

async function syncCheckInStatus() {
  if (!session.identity) {
    checkedIn.value = false
    return
  }
  try {
    const account = await getPointAccount()
    checkedIn.value = Boolean(account.checkedInToday)
  } catch {
    checkedIn.value = false
  }
}

watch(() => session.identity?.id, () => { void syncCheckInStatus() }, { immediate: true })

async function quickCheckIn() {
  const ok = await run(async () => {
    const res = await checkIn()
    checkedIn.value = Boolean(res.checkedInToday ?? true)
  }, '签到成功，已获得 5 积分')
  if (ok) checkedIn.value = true
}

function toggleTopic(next?: string) {
  void router.push({ name: 'home', query: { ...route.query, tag: next === tag.value ? undefined : next } })
}
</script>

<template>
  <div class="browse-page">
    <h1 class="sr-only">发现</h1>
    <div class="browse-layout--three discovery-layout">
      <aside class="browse-rail discovery-nav" aria-label="动态筛选与热门话题">
        <div class="side-panel-rail side-nav">
          <div class="side-nav__section" role="group" aria-label="动态排序">
            <button
              v-for="item in sortItems"
              :key="item.value"
              type="button"
              class="side-nav__item"
              :aria-pressed="sortBy === item.value"
              @click="sortBy = item.value"
            >
              <component :is="item.icon" :size="17" aria-hidden="true" />
              <span>{{ item.label }}</span>
            </button>
          </div>

          <div v-if="topics.length" class="side-nav__section">
            <h2 class="side-nav__label">热门话题</h2>
            <button
              v-for="item in topics.slice(0, 8)"
              :key="item"
              type="button"
              class="side-nav__topic"
              :aria-pressed="tag === item"
              @click="toggleTopic(item)"
            >
              <span class="side-nav__hash" aria-hidden="true">#</span>
              <span>{{ item }}</span>
            </button>
          </div>
        </div>
      </aside>

      <div class="browse-main discovery-feed">
        <ContentFeed :sort-by="sortBy" @topic="toggleTopic" />
      </div>

      <section class="discovery-quick" aria-label="签到与发布">
        <div class="discovery-quick__checkin">
          <div class="discovery-quick__copy">
            <strong>每日签到</strong>
            <span>{{ checkedIn ? '今日积分已到账' : '每日签到领 5 积分' }}</span>
          </div>
          <button
            v-if="session.identity"
            type="button"
            class="checkin-btn"
            :class="{ 'is-done': checkedIn }"
            :disabled="busy || checkedIn"
            @click="quickCheckIn"
          >
            <CheckCircle2 v-if="checkedIn" :size="14" aria-hidden="true" />
            <CalendarCheck v-else :size="14" aria-hidden="true" />
            {{ checkedIn ? '已签到' : '签到 +5' }}
          </button>
          <router-link v-else class="checkin-btn" :to="login">
            <CalendarCheck :size="14" aria-hidden="true" /> 去签到
          </router-link>
        </div>
        <router-link class="discovery-quick__post" :to="{ name: 'posts', query: { new: '1' } }">
          <PenLine :size="14" aria-hidden="true" /> 发布动态
        </router-link>
      </section>

      <aside class="browse-rail browse-rail--trailing discovery-rail" aria-label="校园榜单">
        <RecommendationsPanel />
      </aside>
    </div>
  </div>
</template>

<style scoped>
.discovery-layout {
  grid-template-areas: 'nav quick rail' 'nav feed rail';
  grid-template-rows: auto 1fr;
  row-gap: 20px;
}
.discovery-nav { grid-area: nav; }
.discovery-feed { grid-area: feed; }
.discovery-quick { grid-area: quick; }
.discovery-rail { grid-area: rail; }

.discovery-quick {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  padding: 12px 16px;
  background: var(--color-surface-subtle);
  border-radius: var(--radius-card);
}

.discovery-quick__checkin {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.discovery-quick__copy {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.discovery-quick__copy strong {
  font-size: var(--font-size-base);
  color: var(--color-text);
}

.discovery-quick__copy span {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.checkin-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  flex-shrink: 0;
  height: 30px;
  padding: 0 11px;
  border: 1px solid var(--color-brand-border);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  color: var(--color-brand);
  font-size: var(--font-size-xs);
  font-weight: 650;
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.checkin-btn:hover:not(:disabled) {
  background: var(--color-brand);
  border-color: var(--color-brand);
  color: var(--color-text-on-primary);
}

.checkin-btn.is-done {
  background: var(--color-success-bg);
  border-color: var(--color-success-border);
  color: var(--color-success-text);
  cursor: default;
}

.discovery-quick__post {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 8px 12px;
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-text-secondary);
  transition: background-color var(--transition-fast), color var(--transition-fast);
}

.discovery-quick__post:hover {
  background: var(--color-brand-soft);
  color: var(--color-brand);
}

@media (max-width: 1080px) {
  .discovery-layout {
    grid-template-areas: 'nav quick' 'nav feed' 'rail rail';
  }
}
@media (max-width: 860px) {
  .discovery-layout {
    grid-template-areas: 'quick' 'nav' 'feed' 'rail';
    row-gap: 16px;
  }
  .discovery-nav .side-nav__section + .side-nav__section {
    flex-wrap: nowrap;
    overflow-x: auto;
  }
  .discovery-nav .side-nav__topic { flex-shrink: 0; }
  .discovery-nav .side-nav__section + .side-nav__section .side-nav__label { display: none; }
  .discovery-quick__copy span { display: none; }

  .discovery-nav .side-nav {
    gap: 10px;
  }
  .discovery-nav .side-nav__section {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }
  .discovery-nav .side-nav__label {
    width: 100%;
    margin-bottom: 2px;
    padding-inline: 2px;
  }
  .discovery-nav .side-nav__item,
  .discovery-nav .side-nav__topic {
    width: auto;
    padding: 6px 10px;
    font-size: var(--font-size-sm);
  }
}
</style>
