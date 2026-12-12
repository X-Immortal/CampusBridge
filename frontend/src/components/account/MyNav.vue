<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { ClipboardList, Coins, FileText, Flag, Settings } from '@lucide/vue'

/**
 * 「我的」左导航：只有五个入口，按「我做过什么 → 我的账户」排列。
 * 每一页内部再用 tab 区分更细的身份或状态，导航本身不再平铺这些维度。
 */
const items = [
  { name: 'my-tasks', label: '我的任务', icon: ClipboardList },
  { name: 'my-posts', label: '我的帖子', icon: FileText },
  { name: 'reports', label: '我的举报', icon: Flag },
  { name: 'points', label: '积分账户', icon: Coins },
  { name: 'account', label: '账户设置', icon: Settings }
] as const

/** 详情页归属到它所属的列表，左导航保持高亮。 */
const detailOwners: Record<string, string> = {
  'task-detail': 'my-tasks',
  'task-publish': 'my-tasks',
  'task-draft-edit': 'my-tasks',
  'fulfillment-detail': 'my-tasks',
  'dispute-detail': 'my-tasks',
  'post-detail': 'my-posts',
  'post-publish': 'my-posts',
  'post-edit': 'my-posts',
  'report-decision': 'reports'
}

const route = useRoute()
const active = computed(() => detailOwners[String(route.name ?? '')] ?? String(route.name ?? ''))
</script>

<template>
  <aside class="browse-rail my-rail" aria-label="我的导航">
    <div class="side-panel-rail side-nav">
      <nav class="side-nav__section" aria-label="我的">
        <router-link
          v-for="item in items"
          :key="item.name"
          class="side-nav__item"
          :class="{ 'is-active': active === item.name }"
          :to="{ name: item.name }"
        >
          <component :is="item.icon" :size="15" aria-hidden="true" />
          <span>{{ item.label }}</span>
        </router-link>
      </nav>
    </div>
  </aside>
</template>

<style scoped>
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
