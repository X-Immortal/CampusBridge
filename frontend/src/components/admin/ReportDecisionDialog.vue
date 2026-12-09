<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { dismissReport, punishReport } from '@/api/admin'
import type { Schema } from '@/api/types'
import { useAction } from '@/composables/useRequest'
import { reportSeverities } from '@/constants/governance'

const props = defineProps<{ id: number }>()
const emit = defineEmits<{ decided: [] }>()
type Decision = Schema<'PunishReportRequest'>

const form = ref<FormInstance>()
const mode = ref<'dismiss' | 'punish'>()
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
    fields.disableDays = undefined
  }
})

watch(() => fields.disableAccount, enabled => {
  if (!enabled) fields.disableDays = undefined
})

function open(action: NonNullable<typeof mode.value>) {
  Object.assign(fields, { decisionNote: '', severity: 'MINOR', disableAccount: false, disableDays: undefined })
  mode.value = action
}

async function submit() {
  const action = mode.value
  const id = props.id
  if (!action || !await form.value?.validate().catch(() => false)) return
  const decisionNote = fields.decisionNote.trim()
  const disableAccount = fields.severity === 'SEVERE' && Boolean(fields.disableAccount)
  const success = await run(() => action === 'punish'
    ? punishReport(id, {
      severity: fields.severity,
      decisionNote,
      disableAccount,
      disableDays: disableAccount ? (fields.disableDays || undefined) : undefined
    })
    : dismissReport(id, { decisionNote: decisionNote || undefined }),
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
    destroy-on-close :show-close="!busy" :close-on-click-modal="!busy" :close-on-press-escape="!busy"
  >
    <p>本次决定会处理该目标的全部待处理举报。</p>
    <el-form ref="form" :model="fields" :rules="rules" label-position="top" @submit.prevent="submit">
      <el-form-item v-if="mode === 'punish'" label="处分等级" prop="severity">
        <el-select v-model="fields.severity" style="width: 100%">
          <el-option
            v-for="(label, value) in reportSeverities" :key="value" :value="value"
            :label="`${label}（扣 ${deductions[value]} 信用分）`"
          />
        </el-select>
      </el-form-item>
      <el-form-item v-if="mode === 'punish' && fields.severity === 'SEVERE'">
        <el-checkbox v-model="fields.disableAccount">同时禁用责任账号</el-checkbox>
      </el-form-item>
      <el-form-item v-if="mode === 'punish' && fields.severity === 'SEVERE' && fields.disableAccount" label="封禁天数（选填，留空为永久封禁）">
        <el-input-number
          v-model="fields.disableDays"
          :min="1"
          :max="3650"
          :step="1"
          controls-position="right"
          placeholder="留空表示永久封禁"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="处理说明" prop="decisionNote">
        <el-input v-model="fields.decisionNote" type="textarea" :rows="4" maxlength="500" show-word-limit />
      </el-form-item>
      <div class="actions">
        <el-button :type="mode === 'punish' ? 'danger' : 'primary'" native-type="submit" :loading="busy">确认提交</el-button>
        <el-button :disabled="busy" @click="mode = undefined">取消</el-button>
      </div>
    </el-form>
  </el-dialog>
</template>
