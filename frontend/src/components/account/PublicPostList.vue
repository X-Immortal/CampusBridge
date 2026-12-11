<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { listUserPosts } from '@/api/account'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import PostRow from '@/components/community/PostRow.vue'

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

function openTopic(tag: string) {
  void router.push({ name: 'home', query: { view: 'posts', tag } })
}
</script>

<template>
  <div class="stack">
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无帖子" @retry="reload">
      <div class="pub-post-list">
        <PostRow v-for="post in data?.items" :key="post.id" :post="post" show-status @topic="openTopic" />
      </div>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>

<style scoped>
.pub-post-list { display: grid; }
.pub-post-list > * + * { box-shadow: inset 0 1px 0 var(--list-divider); }
</style>
