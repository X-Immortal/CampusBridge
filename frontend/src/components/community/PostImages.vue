<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { notify } from '@/composables/notify'
import { ChevronLeft, ChevronRight, Plus, X } from '@lucide/vue'
import type { Schema } from '@/api/types'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import { maxPostImages } from '@/constants/community'

defineProps<{ disabled: boolean }>()
const kept = defineModel<Schema<'FileView'>[]>('kept', { required: true })
const files = defineModel<File[]>('files', { required: true })
const picker = ref<HTMLInputElement>()
const formats = ['image/png', 'image/jpeg', 'image/webp']
const previews = new Map<File, string>()

function refreshPreviews(images: File[]) {
  for (const [file, url] of previews) {
    if (!images.includes(file)) {
      URL.revokeObjectURL(url)
      previews.delete(file)
    }
  }
  for (const file of images) {
    if (!previews.has(file)) previews.set(file, URL.createObjectURL(file))
  }
}

watch(files, refreshPreviews, { immediate: true })
onBeforeUnmount(() => refreshPreviews([]))

// 接口按保留列表的顺序展示原图，新上传的图片跟在原图之后。
const thumbnails = computed(() => [
  ...kept.value.map((file, i) => ({
    saved: true, key: file.id, src: file.fileUrl, alt: file.fileName || '已有图片', i, total: kept.value.length
  })),
  ...files.value.map((file, i) => ({
    saved: false, key: previews.get(file), src: previews.get(file), alt: file.name, i, total: files.value.length
  }))
])

function move<T>(items: T[], from: number, to: number) {
  const next = items.slice()
  const [item] = next.splice(from, 1)
  if (item !== undefined) next.splice(to, 0, item)
  return next
}

function shift(saved: boolean, from: number, step: number) {
  if (saved) kept.value = move(kept.value, from, from + step)
  else files.value = move(files.value, from, from + step)
}

function remove(saved: boolean, index: number) {
  if (saved) kept.value = kept.value.filter((_, i) => i !== index)
  else files.value = files.value.filter((_, i) => i !== index)
}

function select(event: Event) {
  const input = event.target as HTMLInputElement
  const selected = Array.from(input.files ?? [])
  input.value = ''
  if (selected.some(file => !formats.includes(file.type))) {
    return notify('warning', '请选择 PNG、JPEG 或 WebP 图片')
  }
  if (selected.some(file => file.size > 5 * 1024 * 1024)) {
    return notify('warning', '请选择单张不超过 5 MB 的图片')
  }
  if (kept.value.length + files.value.length + selected.length > maxPostImages) {
    return notify('warning', '最多添加 ' + maxPostImages + ' 张图片')
  }
  files.value = [...files.value, ...selected]
}

function choose() {
  picker.value?.click()
}

defineExpose({ choose })
</script>

<template>
  <input ref="picker" type="file" hidden :accept="formats.join(',')" multiple :disabled="disabled" @change="select" />
  <div v-if="thumbnails.length" class="post-images">
    <div v-for="(image, index) in thumbnails" :key="image.key" class="thumbnail">
      <BusinessImage v-if="image.saved" :src="image.src" :alt="image.alt" :preview="false" />
      <img v-else :src="image.src" :alt="image.alt" />
      <button
        type="button" class="remove" :disabled="disabled" :aria-label="'移除图片 ' + (index + 1)"
        @click="remove(image.saved, image.i)"
      ><X :size="15" /></button>
      <button
        v-if="image.i > 0" type="button" class="move-left" :disabled="disabled"
        :aria-label="'前移图片 ' + (index + 1)" @click="shift(image.saved, image.i, -1)"
      ><ChevronLeft :size="16" /></button>
      <button
        v-if="image.i + 1 < image.total" type="button" class="move-right" :disabled="disabled"
        :aria-label="'后移图片 ' + (index + 1)" @click="shift(image.saved, image.i, 1)"
      ><ChevronRight :size="16" /></button>
    </div>
    <button
      v-if="thumbnails.length < maxPostImages" type="button" class="more-images"
      :disabled="disabled" aria-label="继续添加图片" @click="choose"
    ><Plus :size="20" /></button>
  </div>
</template>

<style scoped>
.post-images { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 16px; }
.thumbnail, .more-images {
  width: min(104px, (100% - 20px) / 3);
  aspect-ratio: 1;
  border-radius: var(--radius-control);
}
.thumbnail { position: relative; overflow: hidden; }
.thumbnail :is(.el-image, img) { width: 100%; height: 100%; object-fit: cover; }
button { display: grid; place-items: center; padding: 0; }
.thumbnail button {
  position: absolute;
  width: 24px;
  height: 24px;
  color: white;
  background: rgb(0 0 0 / 64%);
  border: 0;
  border-radius: 50%;
}
.remove { top: 5px; right: 5px; }
.move-left { left: 5px; bottom: 5px; }
.move-right { right: 5px; bottom: 5px; }
.thumbnail button:hover { background: var(--color-brand); }
.thumbnail .remove:hover { background: var(--color-danger); }
@media (hover: hover) {
  .thumbnail:not(:hover, :focus-within) :is(.move-left, .move-right) { opacity: 0; }
}
.more-images {
  background: var(--color-surface-subtle);
  color: var(--color-text-muted);
  border: 1px dashed var(--color-border);
}
.more-images:hover { color: var(--color-brand); border-color: currentColor; }
</style>
