<script setup lang="ts">
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { computed, reactive, ref, useId } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { ruleDispute } from '@/api/admin'
import { ApiError } from '@/api/http'
import type { Schema } from '@/api/types'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction } from '@/composables/useRequest'
import { disputeRulings } from '@/constants/governance'

type Ruling = Schema<'ResolveDisputeRequest'>
const formId = useId()
const props = defineProps<{ id: number; latestEvidenceId: number; initialNote: string; rewardType?: Schema<'TaskView'>['rewardType'] }>()
const emit = defineEmits<{ decided: []; conflict: [note: string] }>()
const visible = ref(false)
const form = ref<FormInstance>()
const model = reactive<Partial<Ruling>>({ note: '' })
const rules: FormRules<Ruling> = {
  ruling: [{ required: true, message: '请选择裁决结论', trigger: 'change' }],
  note: [
    { required: true, whitespace: true, message: '请填写裁决说明', trigger: 'blur' },
    { max: 500, message: '裁决说明最多 500 字', trigger: 'blur' }
  ]
}
const { busy, run } = useAction()

const outcomes = {
  NO_FAULT_RELEASE: '任务将取消，双方不能互评。请先核实双方均无过错、无需结算且实物已妥善交接。',
  FAVOR_PROVIDER: '任务将完成，可互评。',
  PROVIDER_BREACH: '任务将取消，记录接单人违约，双方不能互评。',
  REQUESTER_BREACH_SETTLED: '任务将完成，记录发布人违约，可互评。',
  REQUESTER_BREACH_REFUNDED: '任务将取消，记录发布人违约，双方不能互评。'
} satisfies Record<Ruling['ruling'], string>
const outcome = computed(() => {
  if (!model.ruling) return ''
  const settlement = props.rewardType === 'ONLINE'
    ? (['FAVOR_PROVIDER', 'REQUESTER_BREACH_SETTLED'].includes(model.ruling) ? '积分将转给接单人。' : '积分将退回发布人。') : ''
  return settlement + outcomes[model.ruling]
})
const { confirmDiscard } = useUnsavedChanges(() => visible.value && (!!model.note?.trim() || !!model.ruling), () => visible.value && busy.value)
async function close(done?: () => void) { if (await confirmDiscard()) { visible.value = false; done?.() } }

function open() {
  model.ruling = undefined
  model.note = props.initialNote
  visible.value = true
}

async function submit() {
  const id = props.id
  if (!await form.value?.validate().catch(() => false)) return
  const { ruling, note } = model
  if (!ruling || !note?.trim()) return
  if (await run(() => ruleDispute(id, { ruling, note: note.trim(), latestEvidenceId: props.latestEvidenceId }).catch(error => {
    if (error instanceof ApiError && error.status === 409) {
      visible.value = false
      emit('conflict', note)
    }
    throw error
  }), '已提交争议裁决')) {
    visible.value = false
    emit('decided')
  }
}
</script>

<template>
  <el-button type="primary"  @click="open">提交裁决</el-button>
  <el-dialog
    v-model="visible" append-to-body align-center title="处理任务争议" width="min(94vw, 560px)"
    destroy-on-close :close-on-click-modal="false" :before-close="close" :show-close="!busy" :close-on-press-escape="!busy"
  >
    <el-form :id="formId" ref="form" :model="model" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="submit">
      <el-form-item label="裁决结论" prop="ruling">
        <el-select v-model="model.ruling" placeholder="请选择裁决结论" style="width: 100%">
          <el-option v-for="(label, value) in disputeRulings" :key="value" :label="label" :value="value" />
        </el-select>
      </el-form-item>
      <p v-if="outcome" class="decision-outcome" role="status">{{ outcome }}</p>
      <el-form-item label="裁决说明" prop="note">
        <LimitedInput v-model="model.note" type="textarea" :rows="4" maxlength="500" />
      </el-form-item>
    </el-form>
    <template #footer>
      <div class="actions">
        <el-button :disabled="busy" @click="close()">取消</el-button>
        <el-button type="primary" :form="formId" native-type="submit" :loading="busy">提交最终裁决</el-button>
      </div>
    </template>
  </el-dialog>
</template>
