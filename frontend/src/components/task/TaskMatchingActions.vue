<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import type { Schema } from '@/api/types'
import { acceptDirect, cancelTask, createApplication, listMyApplications, withdrawApplication } from '@/api/task'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import { deadlineInFuture } from '@/composables/task/taskState'
import { applicationStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'

const props = defineProps<{ task: Schema<'TaskListItemView'> }>()
const emit = defineEmits<{ updated: [] }>()
const router = useRouter()
const route = useRoute()
const session = useSessionStore()
const { busy, run } = useAction()
const { data, loading, error, load } = useRequest<Schema<'MyTaskApplicationView'>[]>()
const owner = computed(() => !!session.identity && props.task.requesterId === session.identity.id)
const recruiting = computed(() => props.task.status === 'OPEN' && deadlineInFuture(props.task.deadline))
const ownApplication = computed(() => data.value?.find(item => item.task?.id === props.task.id)?.application)
const pending = computed(() => ownApplication.value?.status === 'PENDING')
const mayApply = computed(() => !loading.value && !error.value && !pending.value && ownApplication.value?.status !== 'ACCEPTED')

function reloadApplications() {
  if (session.identity && !owner.value && props.task.matchingMode === 'APPLICATION') return load(listMyApplications)
}

async function cancel() {
  const id = props.task.id
  if (!id) return
  try {
    await ElMessageBox.confirm('取消后将停止招募或审核，已冻结的积分将退回。', '取消任务', { type: 'warning' })
  } catch {
    return
  }
  if (await run(() => cancelTask(id), '任务已取消')) emit('updated')
}

async function take() {
  const id = props.task.id
  if (!id) return
  try {
    await ElMessageBox.confirm('接单后将立即开始履约。', '确认接单', { type: 'info' })
  } catch {
    return
  }
  await run(async () => {
    const fulfillment = await acceptDirect(id)
    if (fulfillment.id) {
      await router.push({ name: 'fulfillment-detail', params: { fulfillmentId: fulfillment.id } })
    } else {
      emit('updated')
    }
  }, '已接单')
}

async function apply() {
  const id = props.task.id
  if (!id) return
  let message: string
  try {
    const result = await ElMessageBox.prompt('请说明你如何完成任务。', '申请接单', {
      inputType: 'textarea',
      inputValidator: value => !!value?.trim() && value.trim().length <= 300 || '请输入 1～300 字申请留言'
    })
    message = result.value.trim()
  } catch {
    return
  }
  if (await run(() => createApplication(id, { message }), '申请已提交')) await reloadApplications()
}

async function withdraw() {
  const id = ownApplication.value?.id
  if (!id) return
  try {
    await ElMessageBox.confirm('确认撤回本次申请？', '撤回申请', { type: 'warning' })
  } catch {
    return
  }
  if (await run(() => withdrawApplication(id), '申请已撤回')) await reloadApplications()
}

watch(() => [props.task.id, session.identity?.id], reloadApplications, { immediate: true })
</script>

<template>
  <div class="actions">
    <template v-if="owner">
      <el-button v-if="task.status === 'OPEN' || task.status === 'PENDING_REVIEW'" type="danger" plain :disabled="busy" @click="cancel">
        {{ task.status === 'PENDING_REVIEW' ? '撤回审核' : '取消任务' }}
      </el-button>
      <router-link :to="{ name: 'task-repost', params: { taskId: task.id } }">
        <el-button>再来一单</el-button>
      </router-link>
    </template>
    <template v-else>
      <template v-if="recruiting">
        <router-link v-if="!session.identity" :to="{ name: 'login', query: { redirect: route.fullPath } }">
          登录后{{ task.matchingMode === 'APPLICATION' ? '申请' : '接单' }}
        </router-link>
        <router-link v-else-if="!session.identity.verified" :to="{ name: 'account', query: { section: 'verification' } }">完成实名后可接单</router-link>
        <el-button v-else-if="task.matchingMode === 'DIRECT_ACCEPT'" type="primary" :disabled="busy" @click="take">
          直接接单
        </el-button>
        <el-button v-else-if="task.matchingMode === 'APPLICATION' && mayApply" type="primary" :disabled="busy" @click="apply">
          {{ ownApplication ? '重新申请' : '申请接单' }}
        </el-button>
      </template>
      <DisplayLabel v-if="session.identity" :value="ownApplication?.status" :labels="applicationStatuses" />
      <el-button v-if="pending && session.identity" :disabled="busy" @click="withdraw">撤回申请</el-button>
      <el-alert v-if="error && recruiting" type="error" :title="error" :closable="false">
        <el-button link type="primary" @click="reloadApplications">重试</el-button>
      </el-alert>
    </template>
  </div>
</template>
