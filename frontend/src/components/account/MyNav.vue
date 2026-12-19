<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { BadgeCheck, Coins, Flag, Lock, ShieldBan, UserRound } from '@lucide/vue'

const items = [
  { name: 'account', section: 'profile', label: '个人资料', icon: UserRound },
  { name: 'account', section: 'verification', label: '校园实名', icon: BadgeCheck },
  { name: 'points', section: 'points', label: '积分账户', icon: Coins },
  { name: 'account', section: 'security', label: '账号安全', icon: Lock },
  { name: 'account', section: 'blocks', label: '黑名单', icon: ShieldBan },
  { name: 'reports', section: 'reports', label: '我的举报', icon: Flag }
] as const

const route = useRoute()
const active = computed(() => {
  if (route.name === 'report-decision') return 'reports'
  if (route.name !== 'account') return route.name
  if (route.query.section === 'password' || route.query.section === 'email') return 'security'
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

@media (min-width: 861px) {
  h2 { font-size: 1.22rem; margin: 0 0 8px 12px; }
  .side-nav__section { gap: 4px; }
  .side-nav__item {
    gap: 10px;
    padding: 10px 12px;
    font-size: var(--font-size-base);
    min-height: 46px;
  }
  .side-nav__item svg { width: 18px; height: 18px; }
}

@media (max-width: 860px) {
  .my-rail .side-nav {
    display: block;
  }

  .my-rail .side-nav__section {
    display: grid;
    grid-template-columns: repeat(6, minmax(0, 1fr));
    gap: 6px;
  }

  .my-rail .side-nav__item {
    justify-content: center;
    white-space: nowrap;
    padding: 7px 2px;
    gap: 5px;
    border-color: var(--color-border-soft);
    font-size: var(--font-size-sm);
  }
}

@media (max-width: 700px) {
  .my-rail .side-nav__section { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
</style>
