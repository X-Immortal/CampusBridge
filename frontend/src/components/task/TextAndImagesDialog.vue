<script setup lang="ts">
import ActionWarning from '@/components/shared/ActionWarning.vue'
import HelpTip from '@/components/shared/HelpTip.vue'
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { computed, ref, useId, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import ImagePicker from '@/components/shared/ImagePicker.vue'

const formId = useId()
const props = defineProps<{
  title: string
  submitLabel: string
  warning?: string
  help?: string
  label: string
  limit: number
  busy?: boolean
  optionalTextWithImages?: boolean
}>()
const emit = defineEmits<{ submit: [text: string, files: File[]] }>()
const visible = defineModel<boolean>({ required: true })
const formRef = ref<FormInstance>()
const form = ref({ text: '' })
const files = ref<File[]>([])
const rules = computed<FormRules>(() => ({
  text: props.optionalTextWithImages
    ? [{ validator: (_, value: string) => !!value.trim() || files.value.length > 0, message: '请填写说明或添加图片' }]
    : [{ required: true, whitespace: true, message: `请填写${props.label}` }]
}))

const { confirmDiscard } = useUnsavedChanges(() => visible.value && (!!form.value.text.trim() || files.value.length > 0), () => visible.value && !!props.busy)
async function close(done?: () => void) {
  if (await confirmDiscard()) { visible.value = false; done?.() }
}

watch(visible, value => {
  if (value) {
    form.value = { text: '' }
    files.value = []
  }
})

async function submit() {
  if (await formRef.value?.validate().catch(() => false)) emit('submit', form.value.text.trim(), [...files.value])
}
</script>

<template>
  <el-dialog
    v-model="visible" append-to-body align-center :title="title" width="min(92vw, 560px)"
    :close-on-click-modal="false" :close-on-press-escape="!busy" :show-close="!busy" :before-close="close" destroy-on-close
  >
    <template #header="{ titleId, titleClass }">
      <span :id="titleId" :class="titleClass">{{ title }}</span>
      <HelpTip v-if="help" :label="title" :text="help" />
    </template>
    <el-form :id="formId" ref="formRef" :model="form" :rules="rules" label-position="top" :disabled="busy" @submit.prevent="submit">
      <el-form-item prop="text" :label="label">
        <LimitedInput v-model="form.text" :aria-required="!optionalTextWithImages" type="textarea" :rows="4" :maxlength="limit" />
      </el-form-item>
      <el-form-item label="图片（最多 9 张）">
        <ImagePicker
          v-model="files" :limit="9" :disabled="busy"
          @update:model-value="optionalTextWithImages && $event.length && formRef?.clearValidate('text')"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <div class="actions">
        <ActionWarning v-if="warning">{{ warning }}</ActionWarning>
        <div class="actions">
          <el-button :disabled="busy" @click="close()">取消</el-button>
          <el-button type="primary" :form="formId" native-type="submit" :loading="busy">{{ submitLabel }}</el-button>
        </div>
      </div>
    </template>
  </el-dialog>
</template>
