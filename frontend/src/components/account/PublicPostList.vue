<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { listUserPosts } from '@/api/account'
import type { Result, Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import FeedPostCard from '@/components/discovery/FeedPostCard.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const props = defineProps<{ userId: number }>()
const router = useRouter()
const page = ref(1)
const { data, loading, error, load } = useRequest<Result<'publicPosts'>>()

const reload = () => load(() => listUserPosts(props.userId, { page: page.value, size: 10 }))

watch(() => props.userId, () => {
  page.value = 1
  void reload()
}, { immediate: true })
watch(page, reload)

function card(post: Schema<'PostView'>): Schema<'ContentItemView'> {
  return {
    itemType: 'POST',
    sourceId: post.id,
    title: post.title,
    summary: post.content,
    tags: post.tags,
    authorId: post.authorId,
    authorName: post.authorName,
    authorAvatarUrl: post.authorAvatarUrl,
    createdAt: post.createdAt,
    viewerLiked: post.viewerLiked,
    viewerMarked: post.viewerMarked,
    likeCount: post.likeCount,
    replyCount: post.replyCount,
    imageCount: post.imageCount,
    images: post.coverUrl ? [post.coverUrl] : []
  }
}

function openTopic(tag: string) {
  void router.push({ name: 'home', query: { view: 'posts', tag } })
}
</script>

<template>
  <div class="stack">
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无帖子" @retry="reload">
      <div class="profile-stream">
        <FeedPostCard
          v-for="post in data?.items ?? []"
          :key="post.id"
          :item="card(post)"
          @topic="openTopic"
        />
      </div>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>

<style scoped>
.profile-stream {
  display: grid;
}
</style>
