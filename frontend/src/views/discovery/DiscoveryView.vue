<script setup lang="ts">
import { CalendarCheck, ShieldCheck } from '@lucide/vue'
import { checkIn } from '@/api/account'
import { useSessionStore } from '@/stores/session'
import { useAction } from '@/composables/useRequest'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'
import ContentFeed from '@/components/discovery/ContentFeed.vue'

const session = useSessionStore()
const { busy, run } = useAction()

async function quickCheckIn() {
  await run(() => checkIn(), '签到成功，已获得 5 积分')
}
</script>

<template>
  <div class="page-narrow stack">
    <RecommendationsPanel />

    <ContentFeed>
      <template #actions>
        <router-link
          v-if="session.identity && !session.identity.verified"
          :to="{ name: 'account', query: { section: 'verification' } }"
        >
          <el-button size="small">
            <ShieldCheck :size="14" class="btn-icon" aria-hidden="true" />
            去实名认证
          </el-button>
        </router-link>
        <el-button
          v-else-if="session.identity"
          size="small"
          :loading="busy"
          @click="quickCheckIn"
        >
          <CalendarCheck :size="14" class="btn-icon" aria-hidden="true" />
          每日签到 +5
        </el-button>
      </template>
    </ContentFeed>
  </div>
</template>

<style scoped>
.btn-icon {
  margin-right: 4px;
}
</style>
