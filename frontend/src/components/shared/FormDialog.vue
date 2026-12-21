<script setup lang="ts">
import { useId } from 'vue'
import { useUnsavedChanges, type DiscardPrompt } from '@/composables/useUnsavedChanges'
import ActionWarning from './ActionWarning.vue'
import HelpTip from './HelpTip.vue'

const visible = defineModel<boolean>({ required: true })
const props = defineProps<{
  title: string
  width?: string
  help?: string
  helpLabel?: string
  dirty: boolean
  busy?: boolean
  prompt?: DiscardPrompt
  warning?: string
  cancelLabel?: string
  submitLabel: string
  danger?: boolean
  disabled?: boolean
}>()
const formId = useId()
const { confirmDiscard } = useUnsavedChanges(
  () => visible.value && props.dirty,
  () => !!props.busy,
  { prompt: props.prompt }
)

async function close() {
  if (await confirmDiscard()) visible.value = false
}
</script>

<template>
  <el-dialog
    :model-value="visible" :title="title" :width="width ?? 'min(94vw, 560px)'"
    append-to-body align-center destroy-on-close :close-on-click-modal="false"
    :show-close="!busy" :close-on-press-escape="!busy" :before-close="close"
  >
    <template #header="{ titleId, titleClass }">
      <span :id="titleId" :class="titleClass">{{ title }}</span>
      <HelpTip v-if="help" :label="helpLabel || title" :text="help" />
    </template>
    <slot :formId="formId" />
    <template #footer>
      <div class="actions">
        <ActionWarning v-if="warning">{{ warning }}</ActionWarning>
        <div class="actions">
          <el-button :disabled="busy" @click="close">{{ cancelLabel ?? '取消' }}</el-button>
          <el-button :type="danger ? 'danger' : 'primary'" native-type="submit" :form="formId"
            :loading="busy" :disabled="disabled">{{ submitLabel }}</el-button>
        </div>
      </div>
    </template>
  </el-dialog>
</template>
