<script setup lang="ts">
import { refreshOnChange } from '@/composables/tabChanges'
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { listUserPosts } from '@/api/account'
import { profilePost, useProfilePage } from '@/composables/profile'
import FeedCard from '@/components/discovery/FeedCard.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const props = defineProps<{ userId: string }>()
const router = useRouter()
const page = defineModel<number>('page', { required: true })
const { data, loading, error, reload } = useProfilePage(() => props.userId, page, listUserPosts)
const posts = computed(() => data.value?.items?.map(profilePost))

refreshOnChange(change => change.kind === 'post' && !!data.value?.items?.some(post => post.id === change.postId), reload)

function openTopic(tag: string) {
  void router.push({ name: 'discovery', query: { tab: 'posts', tag } })
}
</script>

<template>
  <div class="profile-list">
    <LoadState skeleton="list" :loading="loading && !data" :error="error" :empty="!data?.items?.length" illustration="notebook" empty-text="还没有发布帖子" @retry="reload">
      <div class="profile-stream">
        <FeedCard
          v-for="post in posts"
          :key="post.sourceId"
          :item="post" hide-author
          @topic="openTopic"
        />
      </div>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>
