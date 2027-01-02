<script setup lang="ts">
import BanDurationFields from '@/components/admin/BanDurationFields.vue'
import ActionWarning from '@/components/shared/ActionWarning.vue'
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { computed, reactive, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { dismissReport, punishReport } from '@/api/admin'
import { ApiError } from '@/api/http'
import type { Schema } from '@/api/types'
import FormDialog from '@/components/shared/FormDialog.vue'
import { useAction } from '@/composables/useRequest'
import { reportSeverities } from '@/constants/governance'

const props = defineProps<{ id: string; targetLabel: string; targetType?: string; ownerId?: string | null; scope: Schema<'ReportScope'> }>()
const emit = defineEmits<{ decided: []; conflict: [] }>()
type Decision = Pick<Schema<'PunishReportRequest'>, 'severity' | 'decisionNote'> & {
  disableAccount: boolean
  disableDays?: number
}

const form = ref<FormInstance>()
const mode = ref<'dismiss' | 'punish'>()
const banDuration = ref<'temporary' | 'permanent'>('temporary')
const visible = computed({ get: () => Boolean(mode.value), set: open => { if (!open) mode.value = undefined } })
const fields = reactive<Decision>({ decisionNote: '', severity: 'MODERATE', disableAccount: false, disableDays: undefined })
const { busy, run } = useAction()

const disableAccount = computed(() => mode.value === 'punish' && fields.severity === 'SEVERE' && !!fields.disableAccount)
const missingDays = computed(() => disableAccount.value && banDuration.value === 'temporary' && !fields.disableDays)
const taskHelp = '这里只处理任务内容违规。交付或报酬有争议时，由任务双方申请平台介入。'
const submitLabel = computed(() => {
  if (mode.value === 'dismiss') return '驳回全部待处理举报'
  if (!disableAccount.value) return '确认合并处分'
  return banDuration.value === 'permanent' ? '处分并永久封禁' : `处分并封禁 ${fields.disableDays ?? '—'} 天`
})

const rules = computed<FormRules<Decision>>(() => ({
  decisionNote: [
    { required: mode.value === 'punish', whitespace: true, message: '请填写处分说明', trigger: 'blur' },
    { max: 500, message: '处理说明最多 500 字', trigger: 'blur' }
  ]
}))

watch(() => fields.severity, severity => {
  if (severity !== 'SEVERE') {
    fields.disableAccount = false
    fields.disableDays = 7
  }
})

watch(() => fields.disableAccount, enabled => {
  if (enabled && !fields.disableDays) fields.disableDays = 7
})

function open(action: NonNullable<typeof mode.value>) {
  Object.assign(fields, { decisionNote: '', severity: 'MODERATE', disableAccount: false, disableDays: 7 })
  banDuration.value = 'temporary'
  mode.value = action
}

async function submit() {
  const action = mode.value
  const id = props.id
  if (!action || !await form.value?.validate().catch(() => false)) return
  const decisionNote = fields.decisionNote.trim()
  if (missingDays.value) return
  const success = await run(() => (action === 'punish'
    ? punishReport(id, {
      scope: props.scope,
      severity: fields.severity,
      decisionNote,
      disableAccount: disableAccount.value,
      disableDays: disableAccount.value && banDuration.value === 'temporary' ? fields.disableDays : undefined
    })
    : dismissReport(id, { scope: props.scope, decisionNote: decisionNote || undefined })).catch(error => {
      if (error instanceof ApiError && error.status === 409) {
        mode.value = undefined
        emit('conflict')
      }
      throw error
    }),
  action === 'punish' ? '已提交合并处分' : '已合并驳回举报')
  if (success) {
    mode.value = undefined
    emit('decided')
  }
}
</script>

<template>
  <div class="actions">
    <el-button @click="open('dismiss')">合并驳回</el-button>
    <el-button type="danger" plain @click="open('punish')">合并处分</el-button>
  </div>
  <FormDialog
    v-model="visible" v-slot="{ formId }" :title="mode === 'punish' ? '合并处分' : '合并驳回'"
    :busy="busy" :dirty="!!fields.decisionNote.trim()" :danger="mode === 'punish'"
    :submit-label="submitLabel" :disabled="missingDays"
    help-label="任务处分" :help="mode === 'punish' && targetType === 'TASK' ? taskHelp : undefined"
  >
    <ActionWarning v-if="scope.reportCount > 1" class="report-scope">将一并处理针对「{{ targetLabel }}」的 {{ scope.reportCount }} 条举报。</ActionWarning>
    <p v-else class="report-scope">举报对象 <strong>{{ targetLabel }}</strong></p>
    <el-form hide-required-asterisk :id="formId" ref="form" :model="fields" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="submit">
      <el-form-item v-if="mode === 'punish'" label="处分等级" prop="severity">
        <el-select v-model="fields.severity" style="width: 100%">
          <el-option
            v-for="(label, value) in reportSeverities" :key="value" :value="value"
            :label="label"
          />
        </el-select>
      </el-form-item>
      <el-form-item v-if="mode === 'punish' && fields.severity === 'SEVERE'">
        <el-checkbox v-model="fields.disableAccount">同时封禁责任账号 {{ ownerId ? "#" + ownerId : "" }}</el-checkbox>
      </el-form-item>
      <BanDurationFields v-if="disableAccount" v-model="banDuration" v-model:days="fields.disableDays" />
      <el-form-item label="处理说明" prop="decisionNote">
        <LimitedInput v-model="fields.decisionNote" :aria-required="mode === 'punish'" type="textarea" :rows="4" maxlength="500" />
      </el-form-item>
    </el-form>
  </FormDialog>
</template>

<style scoped>
.report-scope { margin: 0 0 16px; overflow-wrap: anywhere; }
</style>
