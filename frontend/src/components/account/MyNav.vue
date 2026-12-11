<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import {
  Bell, Bookmark, ClipboardList, Coins, FileEdit, FileText, Flag,
  Handshake, MessageSquareText, Send, Settings
} from '@lucide/vue'

/**
 * 「我的」统一导航：任务、帖子、举报与账户归在同一处，
 * 头部的头像菜单只留身份、个人主页、后台与退出。
 */
const groups = [
  {
    label: '任务',
    items: [
      { name: 'my-fulfillments', label: '进行中的', icon: Handshake },
      { name: 'my-tasks', label: '发布与接单', icon: ClipboardList },
      { name: 'task-applications', label: '接单申请', icon: Send },
      { name: 'task-drafts', label: '草稿箱', icon: FileEdit }
    ]
  },
  {
    label: '帖子',
    items: [
      { name: 'my-posts', label: '我发布的', icon: FileText },
      { name: 'replied-posts', label: '我回复的', icon: MessageSquareText },
      { name: 'marked-posts', label: '我收藏的', icon: Bookmark }
    ]
  },
  {
    label: '其他',
    items: [
      { name: 'reports', label: '我的举报', icon: Flag },
      { name: 'notifications', label: '通知', icon: Bell },
      { name: 'points', label: '积分账户', icon: Coins },
      { name: 'account', label: '账户设置', icon: Settings }
    ]
  }
] as const

const route = useRoute()
const active = computed(() => String(route.name ?? ''))
</script>

<template>
  <aside class="browse-rail my-rail" aria-label="我的导航">
    <div class="side-panel-rail side-nav">
      <nav v-for="group in groups" :key="group.label" class="side-nav__section" :aria-label="group.label">
        <p class="side-nav__label">{{ group.label }}</p>
        <router-link
          v-for="item in group.items"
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
/* 窄屏时导航收成一条横向滚动的选项条，不给内容让出五行的空白。 */
@media (max-width: 860px) {
  .my-rail .side-nav {
    display: flex;
    gap: 6px;
    margin: 0 calc(-1 * clamp(14px, 3vw, 20px));
    padding: 0 clamp(14px, 3vw, 20px);
    overflow-x: auto;
    scrollbar-width: none;
  }

  .my-rail .side-nav::-webkit-scrollbar {
    display: none;
  }

  .my-rail .side-nav__section {
    display: contents;
  }

  .my-rail .side-nav__label {
    display: none;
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
