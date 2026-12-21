<script setup lang="ts">
import { notify } from '@/composables/notify'
import { Plus, X } from '@lucide/vue'
import type { UploadInstance, UploadUserFile } from 'element-plus'
import { ref } from 'vue'

const props = withDefaults(defineProps<{ limit?: number; disabled?: boolean }>(), { limit: 1 })
const files = defineModel<File[]>({ required: true })
const upload = ref<UploadInstance>()
const entries = ref<UploadUserFile[]>([])

function update(_: UploadUserFile, list: UploadUserFile[]) {
  const valid = list.filter(item => item.raw && item.raw.size <= 5 * 1024 * 1024 && item.raw.type.startsWith('image/'))
  if (valid.length !== list.length) {
    notify('warning', '请选择单张不超过 5 MB 的图片')
    for (const item of list) {
      if (!valid.includes(item) && item.url?.startsWith('blob:')) URL.revokeObjectURL(item.url)
    }
  }
  entries.value = valid
  files.value = valid.flatMap(item => item.raw ? [item.raw] : [])
}

defineExpose({ clear: () => { entries.value = []; files.value = [] } })
</script>

<template>
  <el-upload
    ref="upload"
    :file-list="entries"
    :class="{ attachments: limit > 1, full: entries.length >= limit }"
    :auto-upload="false"
    :list-type="limit > 1 ? 'picture-card' : 'picture'"
    :disabled="props.disabled"
    :limit="props.limit"
    :multiple="props.limit > 1"
    accept="image/*"
    :on-change="update"
    :on-remove="update"
    :on-exceed="() => notify('warning', `最多选择 ${props.limit} 张图片`)"
  >
    <template v-if="limit > 1" #file="{ file }">
      <img :src="file.url" :alt="file.name" />
      <button type="button" class="remove" :aria-label="'移除 ' + file.name" :disabled="disabled"
        @click="upload?.handleRemove(file)"><X :size="15" /></button>
    </template>
    <span v-if="limit > 1" class="add"><Plus :size="20" />添加图片</span>
    <el-button v-else :disabled="props.disabled"><slot>选择图片</slot></el-button>
  </el-upload>
</template>

<style scoped>
.attachments { --thumb-size: 84px; max-width: 100%; }
.attachments :deep(.el-upload-list--picture-card) {
  --el-upload-list-picture-card-size: var(--thumb-size);
  gap: 8px;
}
.attachments :deep(.el-upload-list__item) { margin: 0; }
.attachments :deep(.el-upload--picture-card) { --el-upload-picture-card-size: var(--thumb-size); }
.attachments.full :deep(.el-upload--picture-card) { display: none; }
.add { display: grid; justify-items: center; gap: 4px; font-size: var(--font-size-xs); }
.attachments img { width: 100%; height: 100%; object-fit: cover; }
.remove {
  position: absolute;
  top: 3px;
  right: 3px;
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border: none;
  border-radius: 50%;
  background: rgb(0 0 0 / 65%);
  color: white;
}
@media (max-width: 420px) {
  .attachments { --thumb-size: min(84px, 24vw); }
}
</style>
