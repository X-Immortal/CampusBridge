<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
import { reactive, ref, watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import type { FormInstance } from 'element-plus'
import { cancelCurrentVerification, getMyVerification, submitVerification } from '@/api/account'
import type { Schema } from '@/api/types'
import { ApiError } from '@/api/http'
import { useSessionStore } from '@/stores/session'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction, useRequest } from '@/composables/useRequest'
import { verificationStatuses } from '@/constants/account'
import { formatDateTime } from '@/composables/presentation'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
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
  <LoadState :loading="loading" :error="error" @retry="reload">
    <div class="stack">
      <el-alert
        v-if="verification?.status === 'VERIFIED'"
        type="success"
        show-icon
        :closable="false"
        title="已完成校园实名认证"
      />
      <el-alert
        v-else-if="verification?.status === 'PENDING'"
        type="warning"
        show-icon
        :closable="false"
        title="实名认证审核中"
      />
      <el-alert
        v-else-if="verification?.status === 'REJECTED'"
        type="error"
        show-icon
        :closable="false"
        :title="`认证被驳回：${verification.rejectReason || '请核对材料后重新提交'}`"
      />
      <el-alert
        v-else
        type="info"
        show-icon
        :closable="false"
        title="完成实名认证后可发布或接单，首次认证获 100 积分"
      />

      <el-descriptions v-if="verification?.status" :column="1" border>
        <el-descriptions-item label="审核状态">
          <DisplayLabel :value="verification.status" :labels="verificationStatuses" />
        </el-descriptions-item>
        <el-descriptions-item label="申请时间"><span class="tabular">{{ formatDateTime(verification.createdAt) }}</span></el-descriptions-item>
        <el-descriptions-item v-if="verification.realName" label="姓名">{{ verification.realName }}</el-descriptions-item>
        <el-descriptions-item v-if="verification.studentNumber" label="学号"><span class="mono">{{ verification.studentNumber }}</span></el-descriptions-item>
        <el-descriptions-item v-if="verification.school" label="学校">{{ verification.school }}</el-descriptions-item>
        <el-descriptions-item v-if="verification.department" label="院系">{{ verification.department }}</el-descriptions-item>
        <el-descriptions-item v-if="verification.rejectReason" label="驳回原因">{{ verification.rejectReason }}</el-descriptions-item>
        <el-descriptions-item v-if="verification.evidenceUrl" label="证明材料">
          <BusinessImage :src="verification.evidenceUrl" class="business-thumbnail" alt="实名证明材料" />
        </el-descriptions-item>
      </el-descriptions>

      <div v-if="verification?.status === 'PENDING'" class="actions">
        <el-button :loading="busy" @click="reload">刷新审核状态</el-button>
        <el-button type="danger" plain :loading="busy" @click="withdraw">撤回待审申请</el-button>
      </div>
      <div v-else-if="verification?.status === 'VERIFIED'" class="actions">
        <el-button v-if="!session.identity?.verified" type="primary" :loading="busy" @click="refreshQualification">
          重新同步认证状态
        </el-button>
      </div>
      <el-form v-else ref="detailForm" :model="form" :disabled="busy" label-position="top" @submit.prevent="submit">
        <div class="verify-grid">
          <el-form-item label="真实姓名" prop="realName" :rules="[{ required: true, min: 2, max: 20, message: '请输入 2 至 20 字的真实姓名' }]">
            <el-input v-model.trim="form.realName" maxlength="20" placeholder="与校园卡一致" />
          </el-form-item>
          <el-form-item label="学号" prop="studentNumber" :rules="[{ required: true, pattern: /^[0-9]{6,20}$/, message: '请输入 6 至 20 位数字学号' }]">
            <el-input v-model.trim="form.studentNumber" inputmode="numeric" maxlength="20" placeholder="6～20 位数字" />
          </el-form-item>
        </div>
        <div class="verify-grid">
          <el-form-item label="学校" prop="school" :rules="[{ required: true, message: '请输入学校' }]">
            <el-input v-model.trim="form.school" maxlength="100" placeholder="例如：南京大学" />
          </el-form-item>
          <el-form-item label="院系（选填）">
            <el-input v-model.trim="form.department" maxlength="100" placeholder="例如：软件学院" />
          </el-form-item>
        </div>
        <el-form-item label="校园实名证明照片（校园卡 / 学生证）" required>
          <ImagePicker v-model="files" />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="busy" :disabled="!files.length">提交实名审核</el-button>
      </el-form>
    </div>
  </LoadState>
</template>

<style scoped>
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
