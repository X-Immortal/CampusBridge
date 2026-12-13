<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { ruleDispute } from '@/api/admin'
import { ApiError } from '@/api/http'
import type { Schema } from '@/api/types'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction } from '@/composables/useRequest'
import { releaseEffect } from '@/composables/task/taskState'
import { disputeRulings } from '@/constants/governance'

type Ruling = Schema<'ResolveDisputeRequest'>
const props = defineProps<{ id: number; disabled?: boolean; task?: Schema<'PublicTaskSummary'> }>()
const emit = defineEmits<{ decided: []; conflict: [] }>()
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
  NO_FAULT_RELEASE: '双方信用不变，不开放互评。请先核实双方均无过错、无需结算且实物已妥善交接。',
  FAVOR_PROVIDER: '任务完成，双方按正常完成加分，可互评。',
  PROVIDER_BREACH: '任务终止，接单者扣 15 信用分，不开放互评。',
  REQUESTER_BREACH_SETTLED: '任务完成，发布者扣 15 信用分，接单者按正常完成加分，可互评。',
  REQUESTER_BREACH_REFUNDED: '任务终止，发布者扣 15 信用分，不开放互评。'
} satisfies Record<Ruling['ruling'], string>
const outcome = computed(() => {
  if (!model.ruling) return ''
  if (model.ruling === 'NO_FAULT_RELEASE') return (props.task ? '现在裁决将' + releaseEffect(props.task) + '。' : '') + outcomes[model.ruling]
  const settlement = props.task?.rewardType === 'ONLINE'
    ? (['FAVOR_PROVIDER', 'REQUESTER_BREACH_SETTLED'].includes(model.ruling) ? '托管报酬结算给接单者。' : '托管报酬退回发布者。') : ''
  return settlement + outcomes[model.ruling]
})
const { confirmDiscard } = useUnsavedChanges(() => visible.value && (!!model.note?.trim() || !!model.ruling), () => visible.value && busy.value)
async function close(done?: () => void) { if (await confirmDiscard()) { visible.value = false; done?.() } }

function open() {
  model.ruling = undefined
  model.note = ''
  visible.value = true
}

async function submit() {
  const id = props.id
  if (props.disabled || !await form.value?.validate().catch(() => false)) return
  const { ruling, note } = model
  if (!ruling || !note?.trim()) return
  if (await run(() => ruleDispute(id, { ruling, note: note.trim() }).catch(error => {
    if (error instanceof ApiError && error.status === 409) {
      visible.value = false
      emit('conflict')
    }
    throw error
  }), '已提交争议裁决')) {
    visible.value = false
    emit('decided')
  }
}
</script>

<template>
  <el-button type="primary" :disabled="disabled" @click="open">提交裁决</el-button>
  <el-dialog
    v-model="visible" append-to-body title="裁决履约争议" width="min(94vw, 560px)"
    destroy-on-close :close-on-click-modal="false" :before-close="close" :show-close="!busy" :close-on-press-escape="!busy"
  >
    <el-form ref="form" :model="model" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="submit">
      <el-form-item label="裁决结论" prop="ruling">
        <el-select v-model="model.ruling" placeholder="请选择裁决结论" style="width: 100%">
          <el-option v-for="(label, value) in disputeRulings" :key="value" :label="label" :value="value" />
        </el-select>
      </el-form-item>
      <p v-if="outcome" class="decision-outcome" role="status">{{ outcome }}</p>
      <el-form-item label="裁决说明" prop="note">
        <el-input v-model="model.note" type="textarea" :rows="4" maxlength="500" show-word-limit />
      </el-form-item>
      <div class="actions">
        <el-button type="primary" native-type="submit" :loading="busy">提交最终裁决</el-button>
        <el-button :disabled="busy" @click="close()">取消</el-button>
      </div>
    </el-form>
  </el-dialog>
</template>
