<script setup lang="ts">
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { computed, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { reportTargets } from '@/constants/governance'
import { submitReport } from '@/api/report'
import type { Schema } from '@/api/types'
import FormDialog from '@/components/shared/FormDialog.vue'
import { useAction } from '@/composables/useRequest'
import { useBrowsing } from '@/stores/browsing'

const props = defineProps<{
  targetType: Schema<'CreateReport'>['targetType']
  targetId?: number
  summary?: string | null
  isReply?: boolean
  hideTrigger?: boolean
}>()

const title = computed(() => {
  if (props.targetType === 'USER' && props.summary) return `举报用户「${props.summary}」`
  if (props.targetType === 'REPLY' && props.isReply) return '举报回复'
  return '举报' + reportTargets[props.targetType]
})
const other = '其他'
const quickReasons = ['广告引流 / 联系方式违规', '虚假或误导信息', '言语骚扰 / 人身攻击', other]
const browsing = useBrowsing()
const discardPrompt = { title: '放弃这次举报？', message: '已填写的内容将丢失。', keep: '继续填写', discard: '放弃举报' }
const form = ref<FormInstance>()
const visible = ref<boolean>()
const data = reactive({ reason: '', customReason: '', description: '' })
const rules: FormRules<typeof data> = {
  reason: [{ required: true, message: '请选择举报原因' }],
  customReason: [{ required: true, whitespace: true, max: 100, message: '请填写举报原因，最多 100 字' }],
  description: [{ required: true, whitespace: true, max: 1000, message: '请填写具体情况，最多 1000 字' }]
}
const { busy, run } = useAction()

function open() {
  if (!browsing.requireLogin()) return
  data.reason = ''
  data.customReason = ''
  data.description = ''
  visible.value = true
}

async function submit() {
  const { targetId, targetType } = props
  if (!targetId || !await form.value?.validate().catch(() => false)) return
  await run(async () => {
    await submitReport({
      targetType, targetId,
      reason: data.reason === other ? data.customReason.trim() : data.reason,
      description: data.description.trim()
    })
    visible.value = false
  }, '举报已提交')
}

defineExpose({ open })
</script>

<template>
  <el-button v-if="targetId && !hideTrigger" link @click="open">举报</el-button>
  <FormDialog
    v-if="visible !== undefined" @closed="visible = undefined"
    v-model="visible" v-slot="{ formId }" :title="title" width="min(94vw, 540px)"
    :busy="busy" :dirty="!!(data.description.trim() || data.customReason.trim())"
    :prompt="discardPrompt" submit-label="提交举报"
  >
    <p v-if="targetType !== 'USER' && summary" class="report-target">{{ summary }}</p>
    <el-form hide-required-asterisk :id="formId" ref="form" :model="data" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="submit">
      <el-form-item prop="reason" label="举报原因">
        <div class="reason-presets" role="radiogroup" aria-label="举报原因" aria-required="true">
          <label v-for="preset in quickReasons" :key="preset" class="filter-chip" :class="{ 'is-active': data.reason === preset }">
            <input v-model="data.reason" class="sr-only" type="radio" :name="formId" :value="preset"
              :disabled="busy" @change="form?.clearValidate('reason')" />
            {{ preset }}
          </label>
        </div>
      </el-form-item>
      <el-form-item v-if="data.reason === other" prop="customReason" label="原因简述">
        <LimitedInput v-model="data.customReason" aria-required="true" maxlength="100" />
      </el-form-item>
      <el-form-item prop="description" label="具体情况">
        <LimitedInput
          v-model="data.description"
          aria-required="true"
          maxlength="1000"
          type="textarea"
          :rows="4"
        />
      </el-form-item>
    </el-form>
  </FormDialog>
</template>

<style scoped>
.report-target {
  color: var(--color-text-secondary);
  margin: 0 0 18px;
  overflow-wrap: anywhere;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.reason-presets {
  display: grid;
  width: 100%;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}
.filter-chip {
  justify-content: center;
  cursor: pointer;
  border-radius: var(--radius-control);
  font-size: var(--font-size-sm);
  line-height: 1.5;
}
@media (max-width: 440px) {
  .reason-presets { grid-template-columns: 1fr; }
}
.filter-chip:has(:focus-visible) { outline: 2px solid var(--color-brand); outline-offset: 2px; }
</style>
