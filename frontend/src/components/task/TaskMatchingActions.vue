<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Ellipsis } from '@lucide/vue'
import { ElMessageBox } from 'element-plus'
import type { Result, Schema } from '@/api/types'
import { acceptDirect, cancelTask, createApplication, pageMyApplications, withdrawApplication } from '@/api/task'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { applicationStatuses } from '@/constants/task'
import { formatDateTime } from '@/composables/presentation'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'

const props = defineProps<{ task: Schema<'TaskListItemView'>; recruiting: boolean }>()
const emit = defineEmits<{ updated: [] }>()
const router = useRouter()
const route = useRoute()
const session = useSessionStore()
const overview = useTaskOverviewStore()
const { busy, run } = useAction()
const { data, loading, error, load } = useRequest<Result<'pageMyApplications'>>()
const applying = ref(false)
const applyMessage = ref('')
const applyError = ref('')
const { confirmDiscard } = useUnsavedChanges(() => applying.value && !!applyMessage.value.trim(), () => busy.value && applying.value)

const owner = computed(() => !!session.identity && props.task.requesterId === session.identity.id)
const ownApplication = computed(() => {
  const item = data.value?.items?.[0]
  return item?.task?.id === props.task.id && item?.application?.applicantId === session.identity?.id
    ? item?.application : undefined
})
const pending = computed(() => ownApplication.value?.status === 'PENDING')
const mayApply = computed(() => !loading.value && !error.value && !pending.value && ownApplication.value?.status !== 'ACCEPTED')

function reloadApplications() {
  const taskId = props.task.id
  if (taskId && session.identity && !owner.value && props.task.matchingMode === 'APPLICATION') {
    return load(() => pageMyApplications({ taskId, size: 1 }))
  }
}

async function cancel() {
  const id = props.task.id
  if (!id) return
  try {
    await ElMessageBox.confirm(props.task.rewardType === 'ONLINE' ? '取消后退回托管的 ' + props.task.rewardAmount + ' 积分，不扣信用分。' : '取消后将停止招募或审核，不扣信用分。', '取消任务', {
      type: 'warning', confirmButtonText: '确认取消', cancelButtonText: '保留任务'
    })
  } catch {
    return
  }
  if (await run(() => cancelTask(id), '任务已取消')) emit('updated')
}

async function take() {
  const id = props.task.id
  if (!id) return
  await run(async () => {
    const fulfillment = await acceptDirect(id)
    if (fulfillment.id) {
      void overview.refresh()
      await router.push({ name: 'fulfillment-detail', params: { fulfillmentId: fulfillment.id } })
    } else {
      emit('updated')
    }
  }, '已接单')
}

function startApply() {
  applying.value = true
  applyMessage.value = ''
  applyError.value = ''
}

async function cancelApply() {
  if (!await confirmDiscard()) return
  applying.value = false
  applyMessage.value = ''
  applyError.value = ''
}

async function submitApply() {
  const id = props.task.id
  if (!id) return
  const message = applyMessage.value.trim()
  if (!message || message.length > 300) {
    applyError.value = '请输入 1～300 字申请留言'
    return
  }
  applyError.value = ''
  if (await run(() => createApplication(id, { message }), '申请已提交')) {
    applying.value = false
    applyMessage.value = ''
    await reloadApplications()
  }
}

async function withdraw() {
  const id = ownApplication.value?.id
  if (!id) return
  if (await run(() => withdrawApplication(id), '申请已撤回')) await reloadApplications()
}

watch(() => [props.task.id, session.identity?.id], () => {
  applying.value = false
  void reloadApplications()
}, { immediate: true })
</script>

<template>
  <div v-if="owner || recruiting || ownApplication || error" class="matching-actions">
    <el-dropdown v-if="owner" trigger="click" placement="bottom-end">
      <el-button text :icon="Ellipsis" aria-label="更多任务操作" />
      <template #dropdown>
        <el-dropdown-menu>
          <el-dropdown-item @click="router.push({ name: 'task-repost', params: { taskId: task.id } })">再发一个类似任务</el-dropdown-item>
          <el-dropdown-item v-if="task.status === 'OPEN' || task.status === 'PENDING_REVIEW'" :disabled="busy" @click="cancel">
            {{ task.status === 'PENDING_REVIEW' ? '撤回待审任务' : '取消招募' }}
          </el-dropdown-item>
        </el-dropdown-menu>
      </template>
    </el-dropdown>

    <template v-else>
      <template v-if="recruiting">
        <p v-if="!session.identity" class="matching-prompt">
          <router-link class="action-link" :to="{ name: 'login', query: { redirect: route.fullPath } }">登录</router-link>
          后可{{ task.matchingMode === 'APPLICATION' ? '申请接单' : '直接接单' }}
        </p>
        <router-link
          v-else-if="!session.identity.verified"
          :to="{ name: 'account', query: { section: 'verification', resume: route.fullPath } }"
          class="quiet-control"
        >完成校园实名后可接单</router-link>
        <el-popconfirm
          v-else-if="task.matchingMode === 'DIRECT_ACCEPT'"
           :title="'接单后立即开始任务，解除合作需双方同意。' + (task.deliveryDeadline ? '请在 ' + formatDateTime(task.deliveryDeadline) + ' 前交付。' : '')"
          :width="300"
          confirm-button-text="立即接单"
          cancel-button-text="取消"
          @confirm="take"
        >
          <template #reference>
            <el-button type="primary" class="full-btn" :loading="busy">直接接单</el-button>
          </template>
        </el-popconfirm>
        <template v-else-if="task.matchingMode === 'APPLICATION' && mayApply">
          <el-button
            v-if="!applying"
            type="primary"
            class="full-btn"
            :loading="busy"
            @click="startApply"
          >
            {{ ownApplication ? '重新申请' : '申请接单' }}
          </el-button>
          <form v-else class="apply-box" @submit.prevent="submitApply">
            <el-input
              v-model="applyMessage"
              type="textarea"
              :rows="3"
              maxlength="300"
              show-word-limit
              placeholder="简述时间安排或完成方式…"
              :disabled="busy"
            />
            <p v-if="applyError" class="apply-box__error">{{ applyError }}</p>
            <p class="matching-prompt">被选中后立即接单，解除合作需双方同意。</p>
            <div class="apply-box__actions">
              <el-button type="primary" native-type="submit" size="small" :loading="busy">提交申请</el-button>
              <el-button size="small" :disabled="busy" @click="cancelApply">取消</el-button>
            </div>
          </form>
        </template>
      </template>

      <div v-if="session.identity && ownApplication" class="application-state">
        <strong>我的申请</strong>
        <DisplayLabel :value="ownApplication.status" :labels="applicationStatuses" />
      </div>

      <details v-if="ownApplication?.message">
        <summary>我的申请留言</summary>
        <p class="preserve-lines">{{ ownApplication.message }}</p>
      </details>
      <el-popconfirm
        v-if="pending && session.identity"
        title="确认撤回本次接单申请？"
        confirm-button-text="撤回"
        cancel-button-text="取消"
        confirm-button-type="danger"
        @confirm="withdraw"
      >
        <template #reference>
          <el-button class="full-btn" :loading="busy">撤回申请</el-button>
        </template>
      </el-popconfirm>

      <el-alert v-if="error" type="error" :title="error" :closable="false">
        <el-button link type="primary" @click="reloadApplications">重试</el-button>
      </el-alert>
    </template>
  </div>
</template>

<style scoped>
.matching-actions {
  display: grid;
  gap: 8px;
}

.full-btn { justify-self: end; min-width: 110px; }
summary { cursor: pointer; color: var(--color-text-secondary); font-size: var(--font-size-sm); }
.matching-actions:empty { display: none; }

.apply-box {
  min-width: min(100%, 320px);
  display: grid;
  gap: 8px;
}

.apply-box__error {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-danger-text);
}

.apply-box__actions {
  display: flex;
  justify-content: flex-end;
  gap: 6px;
}

.application-state {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.matching-prompt {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}
</style>
