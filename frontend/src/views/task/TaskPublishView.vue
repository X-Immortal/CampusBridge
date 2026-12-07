<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  createTask, createTaskDraft, getTaskDetail, getTaskDraft, publishTaskDraft, updateTaskDraft
} from '@/api/task'
import type { Schema } from '@/api/types'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import { draftFields } from '@/composables/task/taskForm'
import LoadState from '@/components/shared/LoadState.vue'
import TaskEditor from '@/components/task/TaskEditor.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const { busy, run } = useAction()
const { loading, error, load } = useRequest<Schema<'SaveTaskDraftRequest'>>()
const form = ref(draftFields())
const draftId = computed(() => Number(route.params.draftId) || undefined)
const previousTaskId = computed(() => Number(route.params.taskId) || undefined)
const verified = computed(() => session.identity?.verified)

async function reload() {
  form.value = draftFields()
  if (!verified.value) return
  const draft = draftId.value
  const previous = previousTaskId.value
  await load(async () => {
    const source = draft ? await getTaskDraft(draft) : previous ? await getTaskDetail(previous) : undefined
    if (draftId.value === draft && previousTaskId.value === previous) form.value = draftFields(source, Boolean(previous))
    return form.value
  })
}

async function save(body: Schema<'SaveTaskDraftRequest'>) {
  await run(async () => {
    const draft = draftId.value ? await updateTaskDraft(draftId.value, body) : await createTaskDraft(body)
    if (!draftId.value && draft.id) {
      await router.replace({ name: 'task-draft-edit', params: { draftId: draft.id } })
    }
  }, '草稿已保存')
}

async function publish(body: Schema<'CreateTaskRequest'>) {
  await run(async () => {
    const task = draftId.value ? await publishTaskDraft(draftId.value, body) : await createTask(body)
    await router.replace(task.id ? { name: 'task-detail', params: { taskId: task.id } } : { name: 'my-tasks' })
  })
}

watch([draftId, previousTaskId, verified], reload, { immediate: true })
</script>

<template>
  <section class="stack form-panel">
    <div class="nav-links">
      <router-link :to="{ name: 'tasks' }">任务大厅</router-link>
      <router-link :to="{ name: 'task-drafts' }">草稿箱</router-link>
    </div>
    <h1 class="section-title">{{ draftId ? '编辑任务草稿' : previousTaskId ? '再来一单' : '发布任务' }}</h1>
    <div v-if="!verified" class="stack">
      <el-alert type="info" :closable="false" title="完成校园实名认证后可发布任务" />
      <router-link :to="{ name: 'account', query: { section: 'verification' } }">前往实名认证</router-link>
    </div>
    <LoadState v-else :loading="loading" :error="error" @retry="reload">
      <el-card>
        <TaskEditor v-model="form" :busy="busy" @save="save" @publish="publish" />
      </el-card>
    </LoadState>
  </section>
</template>
