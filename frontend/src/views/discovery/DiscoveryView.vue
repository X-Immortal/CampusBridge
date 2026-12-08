<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { CalendarCheck, CheckCircle2, Compass, PenLine } from '@lucide/vue'
import { checkIn } from '@/api/account'
import { useSessionStore } from '@/stores/session'
import { useAction } from '@/composables/useRequest'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'
import ContentFeed from '@/components/discovery/ContentFeed.vue'

const session = useSessionStore()
const route = useRoute()
const { busy, run } = useAction()
const checkedIn = ref(false)
const login = computed(() => ({ name: 'login', query: { redirect: route.fullPath } }))

watch(() => session.identity?.id, () => { checkedIn.value = false })

async function quickCheckIn() {
  checkedIn.value = await run(checkIn, '签到成功，已获得 5 积分')
}
</script>

<template>
  <div class="browse-page">
    <h1 class="sr-only">发现</h1>
    <div class="browse-layout discovery-layout">
      <div class="browse-main stack"><ContentFeed /></div>
      <aside class="browse-rail discovery-rail" aria-label="快捷入口与榜单">
        <section class="paper-surface discovery-quick">
          <div class="discovery-quick__checkin">
            <div class="discovery-quick__copy">
              <strong>每日签到</strong>
              <span>{{ checkedIn ? '今日积分已到账' : '每天签到领取 5 积分' }}</span>
            </div>
            <button
              v-if="session.identity"
              type="button"
              class="checkin-btn"
              :class="{ 'is-done': checkedIn }"
              :disabled="busy || checkedIn"
              @click="quickCheckIn"
            >
              <CheckCircle2 v-if="checkedIn" :size="15" aria-hidden="true" />
              <CalendarCheck v-else :size="15" aria-hidden="true" />
              {{ checkedIn ? '已签到' : '签到 +5' }}
            </button>
            <router-link v-else class="checkin-btn" :to="login">
              <CalendarCheck :size="15" aria-hidden="true" /> 去签到
            </router-link>
          </div>
          <div class="discovery-quick__links">
            <router-link class="quick-link" :to="{ name: 'posts', query: { new: '1' } }">
              <PenLine :size="15" aria-hidden="true" /> 发个帖子
            </router-link>
            <router-link class="quick-link" :to="{ name: 'tasks' }">
              <Compass :size="15" aria-hidden="true" /> 逛任务大厅
            </router-link>
          </div>
        </section>
        <div class="discovery-rankings"><RecommendationsPanel /></div>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.discovery-quick {
  overflow: hidden;
}

.discovery-quick__checkin {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 15px 16px;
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
  height: 32px;
  padding: 0 12px;
  border: 1px solid var(--color-brand-border);
  border-radius: var(--radius-control);
  background: var(--color-brand-soft);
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

:root[data-style='retro'] .checkin-btn {
  border: 1.5px solid var(--color-border-ink);
  box-shadow: var(--shadow-xs);
}

.discovery-quick__links {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  border-top: 1px solid var(--color-border-soft);
}

.quick-link {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 11px 10px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  transition: background-color var(--transition-fast), color var(--transition-fast);
}

.quick-link + .quick-link {
  border-left: 1px solid var(--color-border-soft);
}

.quick-link:hover {
  background: var(--color-surface-hover);
  color: var(--color-brand);
}

.discovery-rankings {
  display: grid;
  gap: 16px;
}

@media (max-width: 820px) {
  .discovery-layout {
    grid-template-areas: 'quick' 'feed' 'rankings';
  }
  .discovery-rail {
    display: contents;
  }
  .discovery-layout > .browse-main {
    grid-area: feed;
  }
  .discovery-rankings {
    grid-area: rankings;
  }
  .discovery-quick {
    grid-area: quick;
  }
}
</style>
