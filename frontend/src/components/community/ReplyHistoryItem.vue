<script setup lang="ts">
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { computed, ref, watch } from 'vue'
import { ChevronDown, CornerDownRight } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { searchExcerpt } from '@/composables/discovery'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import SearchText from '@/components/discovery/SearchText.vue'
import BusinessImage from '@/components/shared/BusinessImage.vue'

const props = defineProps<{ item: Schema<'MyReplyPostView'>; keyword?: string }>()
const post = computed(() => props.item.post)
const replies = computed(() => props.item.replies ?? [])
const expanded = ref(false)
const visibleReplies = computed(() => expanded.value ? replies.value : replies.value.slice(0, 1))
const compactPost = computed(() => !props.keyword && visibleReplies.value.every(reply => reply.parentContentPreview))

watch([replies, () => props.keyword], ([items, keyword]) => {
  const term = keyword?.toLowerCase()
  expanded.value = !!term && items.some((row, index) => index > 0 && row.content?.toLowerCase().includes(term))
}, { immediate: true })

function excerpt(content?: string) {
  const text = content?.replace(/\s+/g, ' ').trim() ?? ''
  return props.keyword ? searchExcerpt(text, props.keyword) : text
}
</script>

<template>
  <article v-if="post?.id && replies.length" class="reply-group">
    <BrowseLink
      v-for="reply in visibleReplies" :key="reply.id" class="reply"
      :to="{ name: 'post-detail', params: { postId: post.id }, query: { reply: reply.id }, hash: '#post-replies' }"
    >
      <span class="reply-text"><SearchText :text="excerpt(reply.content)" :keyword="keyword" /></span>
      <time v-if="reply.createdAt" :datetime="reply.createdAt" :data-tip="formatDateTime(reply.createdAt)">
        {{ formatRelativeTime(reply.createdAt) }}
      </time>
      <span v-if="reply.parentReplyId" class="parent">
        <CornerDownRight :size="14" aria-hidden="true" />
        <span v-if="reply.parentContentPreview">
          <strong v-if="reply.parentAuthorName">{{ reply.parentAuthorName }}</strong>
          {{ reply.parentContentPreview }}
        </span>
        <span v-else>原评论已不可见</span>
      </span>
    </BrowseLink>

    <BrowseLink class="original" :class="{ compact: compactPost }" :to="{ name: 'post-detail', params: { postId: post.id } }">
      <div class="original-text">
        <div class="original-title">
          <span v-if="post.authorName">{{ post.authorName }} · </span>
          <SearchText :text="post.title ?? ''" :keyword="keyword" />
        </div>
        <div class="original-body"><SearchText :text="excerpt(post.content)" :keyword="keyword" /></div>
      </div>
      <BusinessImage v-if="post.coverUrl" class="cover" :src="post.coverUrl" alt="原帖配图" direct :preview="false" />
    </BrowseLink>

    <button v-if="replies.length > 1" type="button" class="toggle" :aria-expanded="expanded" @click="expanded = !expanded">
      {{ expanded ? '收起' : `展开另外 ${replies.length - 1} 条评论` }}
      <ChevronDown :size="14" aria-hidden="true" />
    </button>
  </article>
</template>

<style scoped>
.reply-group { padding-block: 12px 16px; }
.reply-group + .reply-group { border-top: 1px solid var(--color-divider); }
.reply {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 5px 16px;
  align-items: baseline;
  margin-inline: -8px;
  padding: 6px 8px;
  border-radius: 6px;
  font-size: 15px;
  line-height: 1.65;
}
.reply + .reply { margin-top: 4px; }
.reply-text, .parent > span, .original-title, .original-body {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}
.reply-text { -webkit-line-clamp: 3; }
time { font-size: 12px; color: var(--color-text-muted); }
.parent {
  grid-column: 1 / -1;
  display: flex;
  gap: 7px;
  color: var(--color-text-muted);
  font-size: 13px;
}
.parent svg { flex: none; margin-top: 3px; }
.parent strong { font-weight: 600; color: var(--color-text-secondary); margin-right: 4px; }
.original {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 4px;
  padding: 10px 13px;
  border-radius: 7px;
  background: var(--color-surface-subtle);
  font-size: 13px;
  color: var(--color-text-muted);
}
.original-text { flex: 1; }
.original-title {
  margin-bottom: 3px;
  color: var(--color-text-secondary);
  font-weight: 600;
  text-wrap: balance;
}
.cover { flex: none; width: 76px; height: 58px; border-radius: 5px; }
.compact .original-body { -webkit-line-clamp: 1; }
.compact .cover { height: 46px; }
.reply, .original { transition: background-color var(--transition-fast); }
.reply:hover { background: var(--color-surface-subtle); }
.original:hover { background: var(--color-surface-hover); }
.original:hover .original-title, .toggle:hover { color: var(--color-brand); }
.toggle {
  display: flex;
  gap: 4px;
  align-items: center;
  margin-top: 8px;
  padding: 3px 0;
  font-size: 13px;
  color: var(--color-text-secondary);
  background: none;
  border: 0;
}
.toggle svg { transition: transform var(--transition-fast); }
.toggle[aria-expanded="true"] svg { transform: rotate(180deg); }
@media (max-width: 570px) {
  .reply { font-size: 14px; column-gap: 8px; }
  .original { padding: 9px 10px; gap: 10px; }
  .cover { width: 52px; height: 52px; }
}
</style>
