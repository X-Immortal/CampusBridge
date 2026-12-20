<script setup lang="ts">
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { reactive, ref, useId } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { reportTargets } from '@/constants/governance'
import { submitReport } from '@/api/report'
import type { Schema } from '@/api/types'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'

const props = defineProps<{
  targetType: Schema<'CreateReport'>['targetType']
  targetId?: number
  summary?: string
  hideTrigger?: boolean
}>()

const formId = useId()
const other = '其他'
const quickReasons = ['广告引流 / 联系方式违规', '虚假或误导信息', '言语骚扰 / 人身攻击', other]
const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const form = ref<FormInstance>()
const visible = ref(false)
const data = reactive({ reason: '', customReason: '', description: '' })
const rules: FormRules<typeof data> = {
  reason: [{ required: true, message: '请选择举报原因' }],
  customReason: [{ required: true, whitespace: true, max: 100, message: '请填写举报原因，最多 100 字' }],
  description: [{ required: true, whitespace: true, max: 1000, message: '请填写情况说明，最多 1000 字' }]
}
const { busy, run } = useAction()

const { confirmDiscard } = useUnsavedChanges(() => visible.value && !!(data.reason.trim() || data.description.trim()), () => visible.value && busy.value)
async function close(done?: () => void) {
  if (await confirmDiscard()) {
    visible.value = false
    done?.()
  }
}

function open() {
  if (!session.identity) {
    if (router.hasRoute('login')) void router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  data.reason = ''
  data.customReason = ''
  data.description = ''
  visible.value = true
}

async function submit() {
  if (!props.targetId || !await form.value?.validate().catch(() => false)) return
  await run(async () => {
    await submitReport({
      targetType: props.targetType,
      targetId: props.targetId,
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
  <el-dialog v-model="visible" append-to-body align-center destroy-on-close width="min(94vw, 540px)"
    :title="'举报' + reportTargets[targetType]" :close-on-click-modal="false"
    :before-close="close" :show-close="!busy" :close-on-press-escape="!busy">
    <p class="report-target">{{ summary || reportTargets[targetType] + ' #' + targetId }}</p>
    <el-form :id="formId" ref="form" :model="data" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="submit">
      <el-form-item prop="reason" label="举报原因">
        <div class="reason-presets" role="radiogroup" aria-label="举报原因">
          <label v-for="preset in quickReasons" :key="preset" class="filter-chip" :class="{ 'is-active': data.reason === preset }">
            <input v-model="data.reason" class="sr-only" type="radio" :name="formId" :value="preset"
              :disabled="busy" @change="form?.clearValidate('reason')" />
            {{ preset }}
          </label>
        </div>
      </el-form-item>
      <el-form-item v-if="data.reason === other" prop="customReason" label="其他原因">
        <LimitedInput v-model="data.customReason" maxlength="100" placeholder="填写举报原因" />
      </el-form-item>
      <el-form-item prop="description" label="情况说明">
        <LimitedInput
          v-model="data.description"
          maxlength="1000"
          type="textarea"
          :rows="4"
          placeholder="请补充具体经过、违规片段或核实线索，便于管理员处理"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <div class="actions">
        <el-button :disabled="busy" @click="close()">取消</el-button>
        <el-button type="primary" native-type="submit" :form="formId" :loading="busy">提交举报</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<style scoped>
.report-target {
  color: var(--color-text-secondary);
  margin: 0 0 18px;
  padding-left: 12px;
  border-left: 3px solid var(--color-brand-border);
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
