<script setup lang="ts">
import { refreshOnChange } from '@/composables/tabChanges'
import { computed, watch } from 'vue'
import { useRouter } from 'vue-router'
import { listUserPosts } from '@/api/account'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { profilePost, useProfileScroll } from '@/composables/profile'
import FeedPostCard from '@/components/discovery/FeedPostCard.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const props = defineProps<{ userId: number }>()
const router = useRouter()
const page = defineModel<number>('page', { required: true })
const { data, loading, error, load } = useRequest<Result<'publicPosts'>>()

const posts = computed(() => data.value?.items?.map(profilePost))
const reload = () => load(() => listUserPosts(props.userId, { page: page.value, size: 10 }))

watch([() => props.userId, page], reload, { immediate: true })
useProfileScroll(loading)
refreshOnChange(change => change.kind === 'post' && !!data.value?.items?.some(post => post.id === change.postId), reload)

function openTopic(tag: string) {
  void router.push({ name: 'home', query: { view: 'posts', tag } })
}
</script>

<template>
  <div class="profile-list">
    <LoadState skeleton="list" :loading="loading && !data" :error="error" :empty="!data?.items?.length" illustration="notebook" empty-text="还没有发布帖子" @retry="reload">
      <div class="profile-stream">
        <FeedPostCard
          v-for="post in posts"
          :key="post.sourceId"
          :item="post"
          compact hide-author
          @topic="openTopic"
        />
      </div>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>
