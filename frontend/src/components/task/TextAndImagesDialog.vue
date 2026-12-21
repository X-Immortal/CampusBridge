<script setup lang="ts">
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { computed, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import FormDialog from '@/components/shared/FormDialog.vue'
import ImagePicker from '@/components/shared/ImagePicker.vue'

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
  <FormDialog
    v-model="visible" v-slot="{ formId }" :title="title" width="min(92vw, 560px)"
    :busy="visible && busy" :dirty="!!form.text.trim() || files.length > 0"
    :help="help" :warning="warning" :submit-label="submitLabel"
  >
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
  </FormDialog>
</template>
