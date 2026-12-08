<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { CalendarCheck, Plus } from '@lucide/vue'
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
        <div class="paper-surface discovery-actions">
          <router-link class="paper-action paper-action--primary" :to="{ name: 'task-publish' }">
            <Plus :size="16" aria-hidden="true" /> 发布任务
          </router-link>
          <router-link class="paper-action" :to="{ name: 'posts', query: { new: '1' } }">发帖</router-link>
          <button v-if="session.identity?.verified" type="button" class="paper-action check-in" :disabled="busy || checkedIn" @click="quickCheckIn">
            <CalendarCheck :size="16" aria-hidden="true" /> {{ checkedIn ? '今日已签到' : '每日签到' }}
          </button>
          <router-link
            v-else class="paper-action check-in"
            :to="session.identity ? { name: 'account', query: { section: 'verification' } } : login"
          ><CalendarCheck :size="16" aria-hidden="true" /> 每日签到</router-link>
        </div>
        <div class="discovery-rankings"><RecommendationsPanel /></div>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.discovery-actions { display: grid; grid-template-columns: 5fr 3fr; gap: 8px; padding: 13px; }
.check-in { grid-column: 1 / -1; }
.discovery-rankings { display: grid; gap: 16px; }
@media (max-width: 720px) {
  .discovery-layout { grid-template-areas: "quick" "feed" "rankings"; }
  .discovery-rail { display: contents; }
  .discovery-layout > .browse-main { grid-area: feed; }
  .discovery-rankings { grid-area: rankings; }
  .discovery-actions { grid-area: quick; display: flex; align-items: stretch; }
  .discovery-actions > * { flex: 1; }
}
</style>
