<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, Coins, ShieldCheck } from '@lucide/vue'
import {
  createTask, createTaskDraft, getTaskDetail, getTaskDraft, publishTaskDraft, updateTaskDraft
} from '@/api/task'
import { getPointAccount } from '@/api/account'
import type { Result, Schema } from '@/api/types'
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
const { data: points, load: loadPoints } = useRequest<Result<'account'>>()
const form = ref(draftFields())
const draftId = computed(() => Number(route.params.draftId) || undefined)
const previousTaskId = computed(() => Number(route.params.taskId) || undefined)
const verified = computed(() => session.identity?.verified)

async function reload() {
  form.value = draftFields()
  if (!verified.value) return
  void loadPoints(getPointAccount)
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
  <section class="page-detail stack">
    <nav class="detail-crumb" aria-label="发布导航">
      <router-link class="crumb-back" :to="{ name: 'tasks' }">
        <ArrowLeft :size="15" aria-hidden="true" />
        返回任务大厅
      </router-link>
      <router-link class="crumb-link" :to="{ name: 'task-drafts' }">我的草稿箱</router-link>
    </nav>

    <article v-if="!verified" class="paper-surface verify-gate">
      <div class="verify-gate__body">
        <ShieldCheck :size="24" class="verify-gate__icon" aria-hidden="true" />
        <div class="verify-gate__copy">
          <strong>完成校园实名认证后即可发布任务</strong>
          <p class="muted">实名核验保障双方履约安全，首次通过认证还将获得 100 初始积分。</p>
        </div>
        <router-link :to="{ name: 'account', query: { section: 'verification' } }">
          <el-button type="primary">前往实名认证</el-button>
        </router-link>
      </div>
    </article>

    <LoadState v-else :loading="loading" :error="error" @retry="reload">
      <div class="detail-split">
        <article class="paper-surface publish-card">
          <header class="publish-card__head">
            <h1 class="section-title">{{ draftId ? '编辑任务草稿' : previousTaskId ? '再来一单' : '发布互助任务' }}</h1>
          </header>
          <div class="publish-card__body">
            <TaskEditor
              v-model="form"
              :busy="busy"
              :available-points="points?.balance"
              @save="save"
              @publish="publish"
            />
          </div>
        </article>

        <aside class="detail-rail" aria-label="发布须知与积分余额">
          <section v-if="points" class="paper-surface rail-panel">
            <div class="balance-card__row">
              <span class="balance-card__label">
                <Coins :size="15" aria-hidden="true" />
                当前可用积分
              </span>
              <strong class="balance-card__val tabular">{{ points.balance ?? 0 }}</strong>
            </div>
            <div class="balance-card__sub tabular">
              <span>暂扣积分 {{ points.frozenBalance ?? 0 }}</span>
              <router-link class="action-link" :to="{ name: 'points' }">去签到 / 明细</router-link>
            </div>
          </section>

          <section class="paper-surface rail-panel">
            <h2 class="rail-panel__title">发布须知</h2>
            <ul class="guide-list">
              <li>请勿在标题、说明或交付标准中留下微信号、QQ、手机号等站外联系方式，确认接单后可使用站内私聊沟通。</li>
              <li>路线与取件码等私密信息请填写在“路线与交付提示”栏，仅发布者与当前接单者可见。</li>
              <li>请勿发布需要接单同学垫付大额费用的任务。</li>
            </ul>
          </section>
        </aside>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.verify-gate {
  padding: 22px 24px;
}

.verify-gate__body {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px;
}

.verify-gate__icon {
  color: var(--color-brand);
  flex-shrink: 0;
}

.verify-gate__copy {
  flex: 1;
  display: grid;
  gap: 4px;
}

.verify-gate__copy p {
  margin: 0;
}

.publish-card__head {
  padding: 20px clamp(18px, 3vw, 28px) 16px;
  border-bottom: 1px solid var(--color-border-soft);
}

.publish-card__body {
  padding: 22px clamp(18px, 3vw, 28px) 28px;
}

.rail-panel {
  display: grid;
  gap: 12px;
  padding: 18px 20px;
}

.rail-panel__title {
  margin: 0;
  font-size: var(--font-size-base);
  font-weight: 700;
  color: var(--color-text);
}

.balance-card__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.balance-card__label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.balance-card__val {
  font-size: 1.5rem;
  color: var(--color-gold);
}

.balance-card__sub {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid var(--color-border-soft);
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.guide-list {
  margin: 0;
  padding-left: 18px;
  display: grid;
  gap: 10px;
  font-size: var(--font-size-xs);
  line-height: 1.65;
  color: var(--color-text-secondary);
}
</style>
