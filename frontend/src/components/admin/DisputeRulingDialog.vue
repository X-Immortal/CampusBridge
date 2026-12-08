<script setup lang="ts">
import { reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { ruleDispute } from '@/api/admin'
import type { Schema } from '@/api/types'
import { useAction } from '@/composables/useRequest'
import { disputeRulings } from '@/constants/governance'

type Ruling = Schema<'ResolveDisputeRequest'>
const props = defineProps<{ id: number }>()
const emit = defineEmits<{ decided: [] }>()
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

function open() {
  model.ruling = undefined
  model.note = ''
  visible.value = true
}

async function submit() {
  const id = props.id
  if (!await form.value?.validate().catch(() => false)) return
  const { ruling, note } = model
  if (!ruling || !note?.trim()) return
  if (await run(() => ruleDispute(id, { ruling, note: note.trim() }), '已提交争议裁决')) {
    visible.value = false
    emit('decided')
  }
}
</script>

<template>
  <el-button type="primary" @click="open">提交裁决</el-button>
  <el-dialog
    v-model="visible" append-to-body title="裁决履约争议" width="min(94vw, 560px)"
    destroy-on-close :close-on-click-modal="!busy" :show-close="!busy" :close-on-press-escape="!busy"
  >
    <el-form ref="form" :model="model" :rules="rules" label-position="top" @submit.prevent="submit">
      <el-form-item label="裁决结论" prop="ruling">
        <el-select v-model="model.ruling" placeholder="请选择裁决结论" style="width: 100%">
          <el-option v-for="(label, value) in disputeRulings" :key="value" :label="label" :value="value" />
        </el-select>
      </el-form-item>
      <el-form-item label="裁决说明" prop="note">
        <el-input v-model="model.note" type="textarea" :rows="4" maxlength="500" show-word-limit />
      </el-form-item>
      <div class="actions">
        <el-button type="primary" native-type="submit" :loading="busy">确认裁决</el-button>
        <el-button :disabled="busy" @click="visible = false">取消</el-button>
      </div>
    </el-form>
  </el-dialog>
</template>
