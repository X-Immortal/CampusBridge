<script setup lang="ts">
import HelpTip from '@/components/shared/HelpTip.vue'
import { useRoute, useRouter } from 'vue-router'
import { reactive, ref, watch } from 'vue'
import { BadgeCheck, Clock, CircleX } from '@lucide/vue'
import { ElMessageBox } from 'element-plus'
import type { FormInstance } from 'element-plus'
import { cancelCurrentVerification, getMyVerification, submitVerification } from '@/api/account'
import type { Schema } from '@/api/types'
import { ApiError } from '@/api/http'
import { useSessionStore } from '@/stores/session'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction, useRequest } from '@/composables/useRequest'
import { verificationStatuses } from '@/constants/account'
import VerificationDetails from './VerificationDetails.vue'
import ImagePicker from '@/components/shared/ImagePicker.vue'
import LoadState from '@/components/shared/LoadState.vue'

const session = useSessionStore()
const route = useRoute()
const router = useRouter()
function resume() {
  const path = route.query.resume
  if (typeof path !== 'string' || !path.startsWith('/') || path.startsWith('//')) return
  const target = router.resolve(path)
  if (['task-publish', 'task-detail', 'task-repost', 'task-edit', 'task-draft-edit', 'my-tasks'].includes(String(target.name))) {
    void router.replace(target.fullPath)
  }
}
const detailForm = ref<FormInstance>()
const files = ref<File[]>([])
const form = reactive<Schema<'CreateVerificationRequest'>>({ realName: '', school: '', studentNumber: '', department: '' })
const { data: verification, loading, error, load } = useRequest<Schema<'VerificationDetail'> | null>()
const { busy, run } = useAction()
const reload = () => load(async () => {
  try {
    return await getMyVerification()
  } catch (cause) {
    if (cause instanceof ApiError && cause.code === 'VERIFICATION_NOT_FOUND') return null
    throw cause
  }
})
const initial = ref(JSON.stringify(form))
useUnsavedChanges(() => verification.value?.status !== 'PENDING' && verification.value?.status !== 'VERIFIED' && (JSON.stringify(form) !== initial.value || files.value.length > 0), () => busy.value)
watch(verification, value => {
  if (value?.status === 'VERIFIED') {
    if (session.identity?.verified) resume()
    else void refreshQualification()
  }
  if (value?.status === 'REJECTED') {
    Object.assign(form, { realName: value.realName ?? '', school: value.school ?? '', studentNumber: value.studentNumber ?? '', department: value.department ?? '' })
    initial.value = JSON.stringify(form)
  }
})
void reload()

async function submit() {
  if (!(await detailForm.value?.validate().catch(() => false)) || !files.value[0]) return
  if (await run(() => submitVerification(form, files.value[0]), '实名材料已提交，等待管理员审核')) {
    files.value = []
    await reload()
  }
}

async function withdraw() {
  const current = verification.value
  if (current?.status !== 'PENDING' || !current.id) return
  const verificationId = current.id
  const confirm = await ElMessageBox.confirm(`确认撤回 ${current.school} 的本次实名申请？撤回后可重新提交材料。`, '撤回实名申请', {
    type: 'warning', confirmButtonText: '确认撤回', cancelButtonText: '取消'
  }).then(() => true, () => false)
  if (!confirm) return
  const withdrawn = await run(async () => {
    try {
      await cancelCurrentVerification(verificationId)
    } catch (cause) {
      if (cause instanceof ApiError && cause.status === 409) {
        await reload()
        throw new Error('实名申请已变化，请核对最新状态。')
      }
      throw cause
    }
  }, '申请已撤回')
  if (withdrawn) await reload()
}

async function refreshQualification() {
  if (await run(() => session.renewSession()) && session.identity?.verified) resume()
}
</script>

<template>
  <header class="verification-heading">
    <h1 class="mine-head__title">校园实名<HelpTip
      v-if="!loading && !error && verification?.status !== 'VERIFIED'" label="校园实名"
      text="完成实名后即可发布任务和接单，首次通过可获得 100 积分。"
    /></h1>
    <span v-if="verification?.status && !loading && !error" :class="verification.status.toLowerCase()">
      <BadgeCheck v-if="verification.status === 'VERIFIED'" :size="17" aria-hidden="true" />
      <Clock v-else-if="verification.status === 'PENDING'" :size="16" aria-hidden="true" />
      <CircleX v-else :size="16" aria-hidden="true" />
      {{ verificationStatuses[verification.status] }}
    </span>
  </header>
  <LoadState skeleton="form" :loading="loading" :error="error" @retry="reload">
    <div class="stack">
      <p v-if="verification?.status === 'REJECTED'" class="reject-reason">
        {{ verification.rejectReason || '请核对材料后重新提交' }}
      </p>
      <VerificationDetails v-if="verification" :verification="verification" />

      <div v-if="verification?.status === 'PENDING'" class="actions">
        <el-button :loading="busy" @click="reload">刷新审核状态</el-button>
        <el-button type="danger" plain :loading="busy" @click="withdraw">撤回申请</el-button>
      </div>
      <template v-else-if="verification?.status === 'VERIFIED'">
        <el-button v-if="!session.identity?.verified" type="primary" :loading="busy" @click="refreshQualification">
          刷新审核状态
        </el-button>
      </template>
      <el-form v-else ref="detailForm" :model="form" :disabled="busy" label-position="top" @submit.prevent="submit">
        <div class="verify-grid">
          <el-form-item label="真实姓名" prop="realName" :rules="[{ required: true, min: 2, max: 20, message: '请输入 2 至 20 字的真实姓名' }]">
            <el-input v-model.trim="form.realName" aria-required="true" maxlength="20" />
          </el-form-item>
          <el-form-item label="学号" prop="studentNumber" :rules="[{ required: true, pattern: /^[0-9]{6,20}$/, message: '请输入 6 至 20 位数字学号' }]">
            <el-input v-model.trim="form.studentNumber" aria-required="true" inputmode="numeric" maxlength="20" placeholder="6～20 位数字" />
          </el-form-item>
        </div>
        <div class="verify-grid">
          <el-form-item label="学校" prop="school" :rules="[{ required: true, message: '请输入学校' }]">
            <el-input v-model.trim="form.school" aria-required="true" maxlength="100" />
          </el-form-item>
          <el-form-item label="院系">
            <el-input v-model.trim="form.department" maxlength="100" />
          </el-form-item>
        </div>
        <el-form-item label="校园实名证明照片（校园卡 / 学生证）" required>
          <ImagePicker v-model="files" :disabled="busy" />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="busy" :disabled="!files.length">提交认证申请</el-button>
      </el-form>
    </div>
  </LoadState>
</template>

<style scoped>
.verification-heading, .verification-heading span { display: flex; align-items: center; gap: 12px; }
.verification-heading span { gap: 5px; font-size: var(--font-size-sm); font-weight: 600; }
.verified { color: var(--color-success-text); }
.pending { color: var(--color-warning-text); }
.rejected, .reject-reason { color: var(--color-danger-text); }
p { margin: 0; overflow-wrap: anywhere; }

.verify-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 16px;
}

@media (max-width: 640px) {
  .verify-grid {
    grid-template-columns: 1fr;
  }
}
</style>
