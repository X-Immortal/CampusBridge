<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { BadgeCheck, Coins, Flag, Lock, Shield, ShieldBan, UserRound } from '@lucide/vue'

const items = [
  { name: 'account', section: 'profile', label: '个人资料', icon: UserRound },
  { name: 'account', section: 'verification', label: '校园实名', icon: BadgeCheck },
  { name: 'points', section: 'points', label: '积分账户', icon: Coins },
  { name: 'account', section: 'credit', label: '信用记录', icon: Shield },
  { name: 'account', section: 'email', label: '账号安全', icon: Lock },
  { name: 'account', section: 'blocks', label: '黑名单', icon: ShieldBan },
  { name: 'reports', section: 'reports', label: '我的举报', icon: Flag }
] as const

const route = useRoute()
const active = computed(() => {
  if (route.name === 'report-decision') return 'reports'
  if (route.name !== 'account') return route.name
  if (route.query.section === 'password' || route.query.section === 'security') return 'email'
  return items.find(item => item.name === 'account' && item.section === route.query.section)?.section ?? 'profile'
})
</script>

<template>
  <aside class="browse-rail my-rail" aria-label="个人中心">
    <div class="side-panel-rail side-nav">
      <h2>个人中心</h2>
      <nav class="side-nav__section" aria-label="个人中心栏目">
        <router-link
          v-for="item in items"
          :key="item.section"
          v-slot="{ href, navigate }"
          custom
          :to="{ name: item.name, query: item.name === 'account' ? { section: item.section } : {} }"
        >
          <a class="side-nav__item" :href="href" :aria-current="active === item.section ? 'page' : undefined" @click="navigate">
            <component :is="item.icon" :size="15" aria-hidden="true" />
            <span>{{ item.label }}</span>
          </a>
        </router-link>
      </nav>
    </div>
  </aside>
</template>

<style scoped>
h2 { font-size: 1.12rem; margin: 0 0 14px 10px; }
/* 窄屏时导航收成一行可换行的选项片，不占五行高度，也不把末项挤出屏幕。 */
@media (max-width: 860px) {
  .my-rail .side-nav {
    display: block;
  }

  .my-rail .side-nav__section {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .my-rail .side-nav__item {
    width: auto;
    flex-shrink: 0;
    white-space: nowrap;
    padding: 6px 12px;
    border-color: var(--color-border-soft);
    font-size: var(--font-size-sm);
  }
}
</style>
