<script setup lang="ts">
import { ref } from 'vue'
import { Bookmark, CheckCircle2, FileText, Flame, Lock, MessageSquareText, PenLine } from '@lucide/vue'
import type { Query } from '@/api/types'

defineProps<{
  status?: Query<'listPosts'>['status']
  keyword?: string
  tag?: string
  topics: string[]
  signedIn: boolean
  squareActive: boolean
  mineActive: boolean
  markedActive: boolean
  repliedActive: boolean
}>()

const emit = defineEmits<{
  status: [value: Query<'listPosts'>['status']]
  topic: [value?: string]
  compose: []
}>()

const topicsOpen = ref(false)
</script>

<template>
  <aside class="scope-rail" aria-label="社区范围">
    <button type="button" class="paper-action paper-action--primary compose-btn" @click="emit('compose')">
      <PenLine :size="15" aria-hidden="true" /> 发布新帖
    </button>

    <nav class="side-nav">
      <div class="side-nav__section" role="group" aria-label="帖子分区">
        <button
          type="button"
          class="side-nav__item"
          :aria-pressed="squareActive && !status"
          @click="emit('status', undefined)"
        >
          <Flame :size="16" aria-hidden="true" />
          <span>全部帖子</span>
        </button>
        <button
          type="button"
          class="side-nav__item"
          :aria-pressed="squareActive && status === 'PUBLISHED'"
          @click="emit('status', 'PUBLISHED')"
        >
          <CheckCircle2 :size="16" aria-hidden="true" />
          <span>开放讨论</span>
        </button>
        <button
          type="button"
          class="side-nav__item"
          :aria-pressed="squareActive && status === 'CLOSED'"
          @click="emit('status', 'CLOSED')"
        >
          <Lock :size="16" aria-hidden="true" />
          <span>已关闭</span>
        </button>
      </div>

      <div v-if="signedIn" class="side-nav__section" role="group" aria-label="我的帖子">
        <h2 class="side-nav__label">我的</h2>
        <router-link
          :to="{ name: 'my-posts', query: { q: keyword, tag } }"
          class="side-nav__item"
          :aria-current="mineActive ? 'page' : undefined"
        >
          <FileText :size="16" aria-hidden="true" />
          <span>我的发帖</span>
        </router-link>
        <router-link
          :to="{ name: 'marked-posts', query: { q: keyword, tag } }"
          class="side-nav__item"
          :aria-current="markedActive ? 'page' : undefined"
        >
          <Bookmark :size="16" aria-hidden="true" />
          <span>我的收藏</span>
        </router-link>
        <router-link
          :to="{ name: 'replied-posts', query: { q: keyword, tag } }"
          class="side-nav__item"
          :aria-current="repliedActive ? 'page' : undefined"
        >
          <MessageSquareText :size="16" aria-hidden="true" />
          <span>我回复的</span>
        </router-link>
      </div>

      <div v-if="topics.length" class="side-nav__section" role="group" aria-label="热门话题">
        <h2 class="side-nav__label">热门话题</h2>
        <button
          v-for="item in (topicsOpen ? topics : topics.slice(0, 8))"
          :key="item"
          type="button"
          class="side-nav__topic"
          :aria-pressed="tag === item"
          @click="emit('topic', tag === item ? undefined : item)"
        >
          <span class="side-nav__hash" aria-hidden="true">#</span>
          <span class="side-nav__topic-name">{{ item }}</span>
        </button>
        <button
          v-if="topics.length > 8"
          type="button"
          class="side-nav__more"
          :aria-expanded="topicsOpen"
          @click="topicsOpen = !topicsOpen"
        >
          {{ topicsOpen ? '收起' : `展开全部 ${topics.length} 个` }}
        </button>
      </div>
    </nav>
  </aside>
</template>

<style scoped>
.scope-rail {
  position: sticky;
  top: calc(var(--header-offset, 60px) + 20px);
  align-self: start;
  max-height: calc(100vh - var(--header-offset, 60px) - 36px);
  max-height: calc(100dvh - var(--header-offset, 60px) - 36px);
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: var(--color-border) transparent;
  display: grid;
  gap: 16px;
  min-width: 0;
}

.compose-btn {
  width: 100%;
  justify-content: center;
}

.side-nav {
  gap: 18px;
}

.side-nav__section {
  display: grid;
  gap: 1px;
}

.side-nav__topic-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.side-nav__more {
  justify-self: start;
  margin-top: 4px;
  padding: 2px 10px;
  border: 0;
  background: none;
  color: var(--color-text-muted);
  font-size: var(--font-size-xs);
}

.side-nav__more:hover {
  color: var(--color-brand);
}

@media (max-width: 900px) {
  .scope-rail {
    position: static;
    gap: 10px;
  }

  .side-nav {
    display: grid;
    gap: 6px;
  }

  .side-nav__section {
    display: flex;
    flex-wrap: nowrap;
    gap: 6px;
    overflow-x: auto;
    scrollbar-width: none;
    padding-bottom: 2px;
    mask-image: linear-gradient(to right, #000 calc(100% - 24px), transparent);
  }

  .side-nav__section::-webkit-scrollbar {
    display: none;
  }

  .side-nav__label,
  .side-nav__more {
    display: none;
  }

  .side-nav__item,
  .side-nav__topic {
    width: auto;
    flex-shrink: 0;
    padding: 6px 12px;
    font-size: var(--font-size-sm);
  }
}
</style>
