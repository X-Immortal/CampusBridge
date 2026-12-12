<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { dismissReport, punishReport } from '@/api/admin'
import { ApiError } from '@/api/http'
import type { Schema } from '@/api/types'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction } from '@/composables/useRequest'
import { reportSeverities } from '@/constants/governance'

const props = defineProps<{ id: number; targetLabel?: string; targetType?: string; ownerId?: number; pendingCount?: number }>()
const emit = defineEmits<{ decided: []; conflict: [] }>()
type Decision = Schema<'PunishReportRequest'>

const form = ref<FormInstance>()
const mode = ref<'dismiss' | 'punish'>()
const banDuration = ref<'temporary' | 'permanent'>('temporary')
const visible = computed({ get: () => Boolean(mode.value), set: open => { if (!open) mode.value = undefined } })
const fields = reactive<Decision>({ decisionNote: '', severity: 'MINOR', disableAccount: false, disableDays: undefined })
const { busy, run } = useAction()

const deductions = { MINOR: 10, MODERATE: 20, SEVERE: 35 } satisfies Record<Decision['severity'], number>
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
  Object.assign(fields, { decisionNote: '', severity: 'MINOR', disableAccount: false, disableDays: undefined })
  banDuration.value = 'temporary'
  fields.disableDays = 7
  mode.value = action
}

const { confirmDiscard } = useUnsavedChanges(() => visible.value && !!fields.decisionNote.trim(), () => visible.value && busy.value)
async function close(done?: () => void) { if (await confirmDiscard()) { mode.value = undefined; done?.() } }

async function submit() {
  const action = mode.value
  const id = props.id
  if (!action || !await form.value?.validate().catch(() => false)) return
  const decisionNote = fields.decisionNote.trim()
  const disableAccount = fields.severity === 'SEVERE' && Boolean(fields.disableAccount)
  if (disableAccount && banDuration.value === 'temporary' && !fields.disableDays) return
  const success = await run(() => (action === 'punish'
    ? punishReport(id, {
      severity: fields.severity,
      decisionNote,
      disableAccount,
      disableDays: disableAccount && banDuration.value === 'temporary' ? fields.disableDays : undefined
    })
    : dismissReport(id, { decisionNote: decisionNote || undefined })).catch(error => {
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
  <el-dialog
    v-model="visible" append-to-body :title="mode === 'punish' ? '合并处分' : '合并驳回'" width="min(94vw, 560px)"
    destroy-on-close :show-close="!busy" :close-on-click-modal="false" :before-close="close" :close-on-press-escape="!busy"
  >
    <p>处理针对 <strong>{{ targetLabel || `目标 #${id}` }}</strong> 的全部待处理举报<span v-if="pendingCount">（当前 {{ pendingCount }} 条）</span>。{{ mode === 'punish' ? '同一目标只扣一次信用分。' : '' }}</p>
    <p v-if="mode === 'punish' && targetType === 'TASK'">处置任务内容；进行中的交付与报酬纠纷仍通过争议处理。</p>
    <el-form ref="form" :model="fields" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="submit">
      <el-form-item v-if="mode === 'punish'" label="处分等级" prop="severity">
        <el-select v-model="fields.severity" style="width: 100%">
          <el-option
            v-for="(label, value) in reportSeverities" :key="value" :value="value"
            :label="`${label}（扣 ${deductions[value]} 信用分）`"
          />
        </el-select>
      </el-form-item>
      <el-form-item v-if="mode === 'punish' && fields.severity === 'SEVERE'">
        <el-checkbox v-model="fields.disableAccount">同时封禁责任账号 {{ ownerId ? "#" + ownerId : "" }}</el-checkbox>
      </el-form-item>
      <el-form-item v-if="mode === 'punish' && fields.disableAccount" label="封禁时长">
        <el-radio-group v-model="banDuration"><el-radio-button value="temporary">限时封禁</el-radio-button><el-radio-button value="permanent">永久封禁</el-radio-button></el-radio-group>
      </el-form-item>
      <el-form-item v-if="mode === 'punish' && fields.disableAccount && banDuration === 'temporary'" label="封禁天数">
        <el-input-number
          v-model="fields.disableDays"
          :min="1"
          :max="3650"
          :step="1"
          controls-position="right"
          placeholder="填写天数"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="处理说明" prop="decisionNote">
        <el-input v-model="fields.decisionNote" type="textarea" :rows="4" maxlength="500" show-word-limit />
      </el-form-item>
      <div class="actions">
        <el-button :type="mode === 'punish' ? 'danger' : 'primary'" native-type="submit" :loading="busy" :disabled="mode === 'punish' && fields.disableAccount && banDuration === 'temporary' && !fields.disableDays">{{ mode === 'dismiss' ? '驳回全部待处理举报' : fields.disableAccount ? (banDuration === 'permanent' ? '处分并永久封禁' : `处分并封禁 ${fields.disableDays ?? '—'} 天`) : '确认合并处分' }}</el-button>
        <el-button :disabled="busy" @click="close()">取消</el-button>
      </div>
    </el-form>
  </el-dialog>
</template>
