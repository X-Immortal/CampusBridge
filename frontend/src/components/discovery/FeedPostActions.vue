<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { MessageSquare } from '@lucide/vue'
import { getPostDetail } from '@/api/community'
import type { Schema } from '@/api/types'
import { refreshOnChange } from '@/composables/tabChanges'
import { usePostReactions } from '@/composables/usePostReactions'
import { useAction } from '@/composables/useRequest'
import { useBrowsing } from '@/stores/browsing'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import PostReactionButton from '@/components/community/PostReactionButton.vue'

const props = defineProps<{
  item: Pick<Schema<'ContentItemView'>, 'sourceId' | 'viewerLiked' | 'viewerMarked' | 'likeCount' | 'markCount' | 'replyCount' | 'tags'>
  activeTag?: string
}>()
const emit = defineEmits<{ topic: [tag: string]; unmarked: [] }>()
const browsing = useBrowsing()
const { busy: reacting, run: runReact } = useAction()
const postId = computed(() => props.item.sourceId)
const tags = computed(() => (props.item.tags ?? []).slice(0, 3))
const { liked, marked, likeCount, markCount, toggle: toggleReaction } = usePostReactions(
  () => postId.value, () => props.item
)
const replyCount = ref(0)
watch(() => props.item, item => { replyCount.value = item.replyCount ?? 0 }, { immediate: true })

refreshOnChange(change => change.kind === 'comments' && change.postId === postId.value &&
  (change.action === 'created' || change.action === 'deleted'), async () => {
  const target = postId.value
  if (!target) return
  const detail = await getPostDetail(target).catch(() => undefined)
  if (target === postId.value && detail?.post) replyCount.value = detail.post.replyCount ?? 0
})

async function toggle(kind: 'LIKE' | 'MARK') {
  const target = postId.value
  if (!target || !browsing.requireLogin() || reacting.value) return
  await runReact(async () => {
    const active = await toggleReaction(kind)
    if (kind === 'MARK' && active === false) emit('unmarked')
  })
}
</script>

<template>
  <PostReactionButton
    class="feed-card__action" kind="LIKE" :active="liked" :count="likeCount" :size="15"
    :disabled="reacting" @click="toggle('LIKE')"
  />
  <PostReactionButton
    class="feed-card__action" kind="MARK" :active="marked" :count="markCount" :size="15"
    :disabled="reacting" @click="toggle('MARK')"
  />

  <BrowseLink
    v-if="postId"
    class="feed-card__action"
    :to="{ name: 'post-detail', params: { postId }, hash: '#post-replies' }"
    :aria-label="`查看 ${replyCount} 条评论`"
    data-tip="查看评论"
  >
    <MessageSquare :size="15" aria-hidden="true" />
    <span class="tabular">{{ replyCount }}</span>
  </BrowseLink>

  <button
    v-for="tag in tags"
    :key="tag"
    type="button"
    class="feed-card__tag"
    :aria-pressed="activeTag === tag"
    @click="emit('topic', tag)"
  >
    #{{ tag }}
  </button>
</template>

<style scoped>
.feed-card__action {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 2px;
  border: 0;
  background: transparent;
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-text-muted);
  transition: color var(--transition-fast);
}

.feed-card__action:hover:not(:disabled),
.feed-card__action.is-active {
  color: var(--color-brand);
}

.feed-card__action.is-active {
  font-weight: 650;
}

.feed-card__tag {
  padding: 0;
  border: 0;
  background: none;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  transition: color var(--transition-fast);
}

.feed-card__tag:hover,
.feed-card__tag[aria-pressed='true'] {
  color: var(--color-brand);
}
</style>
