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
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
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
  if (await run(() => submitVerification(form, files.value[0]), '实名材料已提交，等待管理员审核')) {
    files.value = []
    await reload()
  }
}

async function withdraw() {
  const confirm = await ElMessageBox.confirm('撤回后可重新填写并提交实名材料。', '撤回实名申请', {
    type: 'warning', confirmButtonText: '确认撤回', cancelButtonText: '取消'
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
      <el-alert
        v-if="verification?.status === 'VERIFIED'"
        type="success"
        show-icon
        :closable="false"
        title="校园实名认证已通过，你的真实姓名、学号与证明材料仅本人及审核管理员可见。"
      />
      <el-alert
        v-else-if="verification?.status === 'PENDING'"
        type="warning"
        show-icon
        :closable="false"
        title="实名认证材料正在等待管理员人工审核。"
      />
      <el-alert
        v-else-if="verification?.status === 'REJECTED'"
        type="error"
        show-icon
        :closable="false"
        :title="`上次提交已被驳回：${verification.rejectReason || '请核对材料后重新提交'}`"
      />
      <el-alert
        v-else
        type="info"
        show-icon
        :closable="false"
        title="完成校园实名认证后可发布或承接任务；学号首次核准将自动发放 100 初始积分并增加 5 信用分。"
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
          刷新当前会话实名资格
        </el-button>
      </div>
      <el-form v-else ref="detailForm" :model="form" label-position="top" @submit.prevent="submit">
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
