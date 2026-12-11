<script setup lang="ts">
import { Bookmark, FileText, MessageSquareText } from '@lucide/vue'

const navItems = [
  { name: 'my-posts', label: '我的帖子', icon: FileText },
  { name: 'replied-posts', label: '我回复的', icon: MessageSquareText },
  { name: 'marked-posts', label: '我收藏的', icon: Bookmark }
] as const
</script>

<template>
  <section class="page-detail workspace-layout">
    <aside class="browse-rail workspace-rail" aria-label="我的帖子导航">
      <div class="side-panel-rail side-nav">
        <nav class="side-nav__section" aria-label="帖子记录分类">
          <router-link
            v-for="item in navItems"
            :key="item.name"
            :to="{ name: item.name }"
            class="side-nav__item"
            active-class="is-active"
          >
            <component :is="item.icon" :size="16" aria-hidden="true" />
            <span>{{ item.label }}</span>
          </router-link>
        </nav>
      </div>
    </aside>

    <div class="workspace-content stack">
      <slot />
    </div>
  </section>
</template>

<style scoped>
.workspace-content {
  min-width: 0;
}

@media (max-width: 860px) {
  .workspace-rail .side-nav__section {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .workspace-rail .side-nav__item {
    width: auto;
    padding: 6px 12px;
  }
}
</style>
