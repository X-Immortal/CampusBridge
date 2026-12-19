<script setup lang="ts">
import { ElMessage } from 'element-plus'
import type { UploadUserFile } from 'element-plus'
import { ref } from 'vue'

const props = withDefaults(defineProps<{ limit?: number; disabled?: boolean }>(), { limit: 1 })
const files = defineModel<File[]>({ required: true })
const entries = ref<UploadUserFile[]>([])

function update() {
  if (entries.value.some(item => item.raw && (item.raw.size > 5 * 1024 * 1024 || !item.raw.type.startsWith('image/')))) {
    ElMessage.warning('请选择单张不超过 5 MB 的图片')
  }
  entries.value = entries.value.filter(item => item.raw && item.raw.size <= 5 * 1024 * 1024 && item.raw.type.startsWith('image/'))
  files.value = entries.value.flatMap(item => item.raw ? [item.raw] : [])
}

defineExpose({ clear: () => { entries.value = []; files.value = [] } })
</script>

<template>
  <el-upload
    v-model:file-list="entries"
    :auto-upload="false"
    list-type="picture"
    :disabled="props.disabled"
    :limit="props.limit"
    :multiple="props.limit > 1"
    accept="image/*"
    :on-change="update"
    :on-remove="update"
    :on-exceed="() => ElMessage.warning(`最多选择 ${props.limit} 张图片`)"
  >
    <el-button :disabled="props.disabled"><slot>选择图片</slot></el-button>
  </el-upload>
</template>
