<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft } from '@lucide/vue'
import { getPostDetail } from '@/api/community'
import type { Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import LoadState from '@/components/shared/LoadState.vue'
import PostEditor from '@/components/community/PostEditor.vue'

const route = useRoute()
const router = useRouter()
const postId = computed(() => Number(route.params.postId) || undefined)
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

async function submit() {
  const saved = await editor.value?.save()
  if (saved?.id) await router.replace({ name: 'post-detail', params: { postId: saved.id } })
}

watch(postId, reload, { immediate: true })
</script>

<template>
  <section class="page-detail stack">
    <nav class="detail-crumb" aria-label="发布导航">
      <router-link class="crumb-back" :to="{ name: 'home', query: { view: 'posts' } }">
        <ArrowLeft :size="15" aria-hidden="true" />
        返回校园社区
      </router-link>
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <div class="publish-layout">
        <article class="paper-surface publish-card">
          <header class="publish-card__head">
            <h1 class="section-title">{{ editing ? '编辑帖子' : '发布帖子' }}</h1>
          </header>
          <div class="publish-card__body">
            <PostEditor ref="editor" :post="post" :existing-images="images">
              <div class="publish-actions">
                <el-button type="primary" :loading="editor?.busy" @click="submit">
                  {{ editing ? '保存修改' : '发布' }}
                </el-button>
                <el-button :disabled="editor?.busy" @click="router.back()">取消</el-button>
              </div>
            </PostEditor>
          </div>
        </article>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.publish-layout {
  width: min(100%, 860px);
  margin-inline: auto;
}

.publish-card__head {
  padding: 20px clamp(18px, 3vw, 28px) 16px;
  border-bottom: 1px solid var(--color-border-soft);
}

.publish-card__body {
  padding: 22px clamp(18px, 3vw, 28px) 28px;
}

.publish-card__head .section-title {
  margin: 0;
}

.publish-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding-top: 8px;
}
</style>
