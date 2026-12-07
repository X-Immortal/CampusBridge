<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessageBox } from 'element-plus'
import type { FormInstance } from 'element-plus'
import { cancelCurrentVerification, getMyVerification, submitVerification } from '@/api/account'
import type { Schema } from '@/api/types'
import { ApiError } from '@/api/http'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import { verificationStatuses } from '@/constants/account'
import { formatDateTime } from '@/composables/presentation'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import ImagePicker from '@/components/shared/ImagePicker.vue'
import LoadState from '@/components/shared/LoadState.vue'

const session = useSessionStore()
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
void reload()

async function submit() {
  if (!(await detailForm.value?.validate().catch(() => false)) || !files.value[0]) return
  if (await run(() => submitVerification(form, files.value[0]), '实名材料已提交')) {
    files.value = []
    await reload()
  }
}

async function withdraw() {
  const confirm = await ElMessageBox.confirm('撤回后可重新提交实名材料。', '撤回实名申请', {
    type: 'warning', confirmButtonText: '撤回'
  }).then(() => true, () => false)
  if (confirm && await run(cancelCurrentVerification, '申请已撤回')) await reload()
}

async function refreshQualification() {
  await run(() => session.renewSession(), '实名资格已刷新')
}
</script>

<template>
  <LoadState :loading="loading" :error="error" @retry="reload">
    <div class="stack form-panel">
      <el-descriptions v-if="verification?.status" :column="1" border>
        <el-descriptions-item label="审核状态">{{ verificationStatuses[verification.status] }}</el-descriptions-item>
        <el-descriptions-item label="申请时间">{{ formatDateTime(verification.createdAt) }}</el-descriptions-item>
        <el-descriptions-item v-if="verification.realName" label="姓名">{{ verification.realName }}</el-descriptions-item>
        <el-descriptions-item v-if="verification.school" label="学校">{{ verification.school }}</el-descriptions-item>
        <el-descriptions-item v-if="verification.department" label="院系">{{ verification.department }}</el-descriptions-item>
        <el-descriptions-item v-if="verification.rejectReason" label="驳回原因">{{ verification.rejectReason }}</el-descriptions-item>
        <el-descriptions-item v-if="verification.evidenceUrl" label="证明材料">
          <BusinessImage :src="verification.evidenceUrl" class="business-thumbnail" alt="实名证明材料" />
        </el-descriptions-item>
      </el-descriptions>
      <div v-if="verification?.status === 'PENDING'" class="actions">
        <el-button :loading="busy" @click="reload">刷新审核状态</el-button>
        <el-button type="danger" plain :loading="busy" @click="withdraw">撤回申请</el-button>
      </div>
      <div v-else-if="verification?.status === 'VERIFIED'" class="actions">
        <el-button v-if="!session.identity?.verified" type="primary" :loading="busy" @click="refreshQualification">更新当前会话的实名资格</el-button>
      </div>
      <el-form v-else ref="detailForm" :model="form" label-position="top" @submit.prevent="submit">
        <el-form-item label="真实姓名" prop="realName" :rules="[{ required: true, min: 2, max: 20, message: '请输入 2 至 20 字的真实姓名' }]">
          <el-input v-model.trim="form.realName" maxlength="20" />
        </el-form-item>
        <el-form-item label="学号" prop="studentNumber" :rules="[{ required: true, pattern: /^[0-9]{6,20}$/, message: '请输入 6 至 20 位数字学号' }]">
          <el-input v-model.trim="form.studentNumber" inputmode="numeric" maxlength="20" />
        </el-form-item>
        <el-form-item label="学校" prop="school" :rules="[{ required: true, message: '请输入学校' }]">
          <el-input v-model.trim="form.school" maxlength="100" />
        </el-form-item>
        <el-form-item label="院系"><el-input v-model.trim="form.department" maxlength="100" /></el-form-item>
        <el-form-item label="实名证明" required><ImagePicker v-model="files" /></el-form-item>
        <el-button type="primary" native-type="submit" :loading="busy" :disabled="!files.length">提交材料</el-button>
      </el-form>
    </div>
  </LoadState>
</template>
