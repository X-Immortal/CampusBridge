<script setup lang="ts">
import { imageAccept, imageError } from '@/constants/validation'
import { notify } from '@/composables/notify'
import { Plus, X } from '@lucide/vue'
import type { UploadInstance, UploadUserFile } from 'element-plus'
import { computed, ref, watch } from 'vue'

const props = withDefaults(defineProps<{ limit?: number; disabled?: boolean }>(), { limit: 1 })
const files = defineModel<File[]>({ required: true })
const upload = ref<UploadInstance>()
const entries = ref<UploadUserFile[]>([])

const preview = ref<number>()
const sources = computed(() => entries.value.flatMap(item => item.url ? [item.url] : []))

function update(file: UploadUserFile, list: UploadUserFile[]) {
  const error = file.raw && imageError(file.raw)
  if (error) {
    notify('warning', error)
    if (file.url?.startsWith('blob:')) URL.revokeObjectURL(file.url)
  }
  entries.value = list.filter(item => item.raw && !imageError(item.raw))
  files.value = entries.value.flatMap(item => item.raw ? [item.raw] : [])
}

watch(files, value => {
  if (value.length) return
  preview.value = undefined
  for (const item of entries.value) {
    if (item.url?.startsWith('blob:')) URL.revokeObjectURL(item.url)
  }
  entries.value = []
})
</script>

<template>
  <el-upload
    ref="upload"
    :file-list="entries"
    :class="{ attachments: !$slots.default, single: limit === 1, full: entries.length >= limit }"
    :auto-upload="false"
    :list-type="$slots.default ? 'text' : 'picture-card'"
    :show-file-list="!$slots.default"
    :disabled="props.disabled"
    :limit="props.limit"
    :multiple="props.limit > 1"
    :accept="imageAccept"
    :on-change="update"
    :on-remove="update"
    :on-exceed="() => notify('warning', `最多选择 ${props.limit} 张图片`)"
  >
    <template #file="{ file, index }">
      <button type="button" class="preview" :aria-label="'预览 ' + file.name" @click="preview = index">
        <img :src="file.url" alt="" />
      </button>
      <button type="button" class="remove" :aria-label="'移除 ' + file.name" :disabled="disabled"
        @click="upload?.handleRemove(file)"><X :size="15" /></button>
    </template>
    <el-button v-if="$slots.default" :disabled="props.disabled"><slot /></el-button>
    <span v-else class="add"><Plus :size="20" />添加图片</span>
  </el-upload>
  <el-image-viewer v-if="preview !== undefined && sources.length" teleported hide-on-click-modal
    :url-list="sources" :initial-index="preview" :show-progress="sources.length > 1" @close="preview = undefined" />
</template>

<style scoped>
.attachments { --thumb-size: 84px; max-width: 100%; }
.attachments :deep(.el-upload-list--picture-card) {
  --el-upload-list-picture-card-size: var(--thumb-size);
  gap: 8px;
}
.attachments :deep(.el-upload-list__item) { margin: 0; }
.attachments :deep(.el-list-leave-active) { display: none; transition: none; }
.attachments.single :deep(.el-upload-list__item),
.attachments.single :deep(.el-upload--picture-card) { width: 144px; height: 96px; }
.preview {
  display: block;
  width: 100%;
  height: 100%;
  border: 0;
  padding: 0;
  background: var(--color-surface-subtle);
  cursor: zoom-in;
}
.preview:focus-visible { outline-offset: -3px; }
.attachments.single img { object-fit: contain; }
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
