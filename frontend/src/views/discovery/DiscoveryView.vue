<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ArrowRight, CalendarCheck, Plus, ShieldCheck } from '@lucide/vue'
import { checkIn } from '@/api/account'
import { useSessionStore } from '@/stores/session'
import { useAction } from '@/composables/useRequest'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'
import ContentFeed from '@/components/discovery/ContentFeed.vue'

const router = useRouter()
const session = useSessionStore()
const { busy, run } = useAction()

async function quickCheckIn() {
  await run(() => checkIn(), '签到成功，已获得 5 积分')
}
</script>

<template>
  <div class="discovery-layout">
    <section class="discovery-main">
      <ContentFeed />
    </section>

    <aside class="discovery-rail" aria-label="快捷入口与精选榜单">
      <el-card class="action-card">
        <div class="action-card__stack">
          <router-link v-if="router.hasRoute('task-publish')" :to="{ name: 'task-publish' }" class="full-width">
            <el-button type="primary" class="full-width">
              <Plus :size="15" class="btn-icon" aria-hidden="true" />
              发布互助任务
            </el-button>
          </router-link>

          <div class="rail-shortcuts">
            <router-link v-if="router.hasRoute('tasks')" :to="{ name: 'tasks' }" class="rail-shortcut">
              <span>任务大厅</span>
              <ArrowRight :size="13" aria-hidden="true" />
            </router-link>
            <router-link v-if="router.hasRoute('posts')" :to="{ name: 'posts' }" class="rail-shortcut">
              <span>校园社区</span>
              <ArrowRight :size="13" aria-hidden="true" />
            </router-link>
          </div>

          <div v-if="session.identity && !session.identity.verified" class="rail-utility">
            <router-link :to="{ name: 'account', query: { section: 'verification' } }" class="full-width">
              <el-button size="small" class="full-width">
                <ShieldCheck :size="14" class="btn-icon" aria-hidden="true" />
                完成校园实名认证
              </el-button>
            </router-link>
          </div>

          <div v-else-if="session.identity" class="rail-utility rail-utility--row">
            <el-button size="small" :loading="busy" @click="quickCheckIn">
              <CalendarCheck :size="14" class="btn-icon" aria-hidden="true" />
              每日签到 +5
            </el-button>
            <router-link v-if="router.hasRoute('points')" :to="{ name: 'points' }" class="action-link">
              积分明细
              <ArrowRight :size="13" aria-hidden="true" />
            </router-link>
          </div>
        </div>
      </el-card>

      <RecommendationsPanel />
    </aside>
  </div>
</template>

<style scoped>
.btn-icon {
  margin-right: 4px;
}

.discovery-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 316px;
  gap: 20px;
  align-items: start;
}

.discovery-main {
  min-width: 0;
}

.discovery-rail {
  position: sticky;
  top: calc(var(--header-height) + 20px);
  display: grid;
  gap: 16px;
}

.action-card__stack {
  display: grid;
  gap: 10px;
}

.rail-shortcuts {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

.rail-shortcut {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  padding: 8px 11px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text);
  background: var(--color-surface);
  border: 1px solid var(--color-border-ink);
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

:root[data-style='retro'] .rail-shortcut {
  box-shadow: var(--shadow-xs);
}

.rail-shortcut:hover {
  background: var(--color-surface-hover);
  color: var(--color-brand);
  border-color: var(--color-brand);
}

:root[data-style='retro'] .rail-shortcut:hover {
  border-color: var(--color-border-ink);
}

.rail-utility {
  padding-top: 10px;
  border-top: 1px solid var(--color-border-soft);
}

.rail-utility--row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.full-width {
  width: 100%;
}

@media (max-width: 920px) {
  .discovery-layout {
    grid-template-columns: 1fr;
  }

  .discovery-rail {
    position: static;
  }
}
</style>
