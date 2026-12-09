<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { submitReport } from '@/api/report'
import type { Schema } from '@/api/types'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'

const props = defineProps<{
  targetType: Schema<'CreateReport'>['targetType']
  targetId?: number
  label?: string
  hideTrigger?: boolean
  fulfillmentId?: number
}>()

const quickReasons = ['广告引流 / 联系方式违规', '虚假或误导信息', '言语骚扰 / 人身攻击', '其他违规内容']
const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const form = ref<FormInstance>()
const visible = ref(false)
const data = reactive({ reason: '', description: '' })
const rules: FormRules<typeof data> = {
  reason: [{ required: true, whitespace: true, max: 100, message: '请填写举报原因，最多 100 字' }],
  description: [{ required: true, whitespace: true, max: 1000, message: '请填写情况说明，最多 1000 字' }]
}
const { busy, run } = useAction()

const { confirmDiscard } = useUnsavedChanges(() => visible.value && !!(data.reason.trim() || data.description.trim()), () => visible.value && busy.value)
async function close(done?: () => void) {
  if (await confirmDiscard()) {
    visible.value = false
    data.reason = ''
    data.description = ''
    done?.()
  }
}

function open() {
  if (!session.identity) {
    if (router.hasRoute('login')) void router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  visible.value = true
}

function choosePreset(preset: string) {
  data.reason = preset
}

async function submit() {
  if (!props.targetId || !await form.value?.validate().catch(() => false)) return
  await run(async () => {
    await submitReport({
      targetType: props.targetType,
      targetId: props.targetId,
      reason: data.reason.trim(),
      description: data.description.trim()
    })
    visible.value = false
    form.value?.resetFields()
  }, '举报已提交')
}

defineExpose({ open })
</script>

<template>
  <el-button v-if="targetId && !hideTrigger" link @click="open">{{ label || '举报' }}</el-button>
  <el-dialog v-model="visible" append-to-body title="提交举报" width="min(92vw, 540px)" :close-on-click-modal="false" :before-close="close" :show-close="!busy" :close-on-press-escape="!busy">
    <p v-if="fulfillmentId" class="dialog-consequence">交付或报酬有分歧？<router-link class="action-link" :to="{ name: 'fulfillment-detail', params: { fulfillmentId } }">前往任务进展申请争议处理</router-link></p>
    <el-form ref="form" :model="data" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="submit">
      <div class="reason-presets" role="group" aria-label="常见举报原因">
        <button
          v-for="preset in quickReasons"
          :key="preset"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': data.reason === preset }"
          :disabled="busy"
          @click="choosePreset(preset)"
        >
          {{ preset }}
        </button>
      </div>
      <el-form-item prop="reason" label="举报原因">
        <el-input v-model="data.reason" maxlength="100" show-word-limit placeholder="可点选上方常见原因，或自行简述" />
      </el-form-item>
      <el-form-item prop="description" label="情况说明">
        <el-input
          v-model="data.description"
          maxlength="1000"
          type="textarea"
          :rows="4"
          show-word-limit
          placeholder="请补充具体经过、违规片段或核实线索，便于管理员处理"
        />
      </el-form-item>
      <div class="actions">
        <el-button type="primary" native-type="submit" :loading="busy">提交举报</el-button>
        <el-button :disabled="busy" @click="close()">取消</el-button>
      </div>
    </el-form>
  </el-dialog>
</template>

<style scoped>
.reason-presets {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 14px;
}
</style>
