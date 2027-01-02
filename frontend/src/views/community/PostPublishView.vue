<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import EditorHeader from '@/components/shared/EditorHeader.vue'
import { getPostDetail } from '@/api/community'
import type { Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import LoadState from '@/components/shared/LoadState.vue'
import PostEditor from '@/components/community/PostEditor.vue'

const route = useRoute()
const router = useRouter()
const postId = computed(() => String(route.params.postId ?? '') || undefined)
const { data, loading, error, load } = useRequest<Awaited<ReturnType<typeof getPostDetail>>>()
const editor = ref<InstanceType<typeof PostEditor>>()

const post = computed<Schema<'PostView'> | undefined>(() => data.value?.post)
const images = computed(() => data.value?.images)
const editing = computed(() => Boolean(postId.value))

useUnsavedChanges(
  () => Boolean(editor.value?.isDirty()),
  () => Boolean(editor.value?.busy)
)

function reload() {
  data.value = undefined
  if (postId.value) void load(() => getPostDetail(postId.value!))
}

function afterSave(saved: Schema<'PostView'>) {
  if (saved.id) void router.replace({ name: 'post-detail', params: { postId: saved.id } })
}

watch(postId, reload, { immediate: true })
</script>

<template>
  <EditorHeader :title="editing ? '编辑帖子' : '发布帖子'" :fallback="{ name: 'discovery', query: { tab: 'posts' } }" />
  <LoadState skeleton="form" :loading="loading" :error="error" @retry="reload">
    <PostEditor ref="editor" :post="post" :existing-images="images" @saved="afterSave" />
  </LoadState>
</template>
