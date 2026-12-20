<script setup lang="ts">
import { computed, ref, useTemplateRef } from 'vue'
import BusinessImage from '@/components/shared/BusinessImage.vue'

const props = withDefaults(defineProps<{
  images: string[]
  title?: string
  lazy?: boolean
}>(), { lazy: true })
const thumbnails = useTemplateRef<InstanceType<typeof BusinessImage>[]>('thumbnails')
const viewer = useTemplateRef('viewer')
const active = ref<number>()

// 按帖子配图顺序取实际地址，包括仅作者可见的临时图片地址。
const sources = computed<string[]>(() => {
  const loaded = new Map(thumbnails.value?.map(image => [image.original, image.source]))
  return props.images.flatMap(src => loaded.get(src) || [])
})

function open(src: string) {
  const url = thumbnails.value?.find(image => image.original === src)?.source
  if (!url) return
  const index = sources.value.indexOf(url)
  if (index >= 0) active.value = index
}

let start: Touch | undefined
function cancelSwipe() { start = undefined }

function startSwipe(event: TouchEvent) {
  start = undefined
  if (event.touches.length !== 1 || sources.value.length < 2 || !(event.target instanceof HTMLImageElement)) return
  // 放大后仍可用单指拖动原图。
  const bounds = event.target.getBoundingClientRect()
  if (bounds.width > window.innerWidth || bounds.height > window.innerHeight || bounds.width > event.target.offsetWidth + 1) return
  start = event.touches[0]
  event.stopPropagation()
}

function endSwipe(event: TouchEvent) {
  const from = start
  start = undefined
  const to = event.changedTouches[0]
  if (!from || !to || active.value == null || from.identifier !== to.identifier) return
  const dx = to.clientX - from.clientX
  if (Math.abs(dx) > 48 && Math.abs(dx) > Math.abs(to.clientY - from.clientY) * 1.5) {
    viewer.value?.setActiveItem(active.value + (dx < 0 ? 1 : -1))
  }
}
</script>

<template>
  <BusinessImage
    v-for="(src, index) in images" :key="src" ref="thumbnails" class="gallery-image" direct
    :src="src" :alt="(title || '帖子') + '，配图 ' + (index + 1)" :lazy="lazy"
    :preview="false" :fit="images.length === 1 ? 'contain' : 'cover'"
    role="button" tabindex="0" @click="open(src)" @keydown.enter.prevent="open(src)" @keydown.space.prevent="open(src)"
  />
  <Teleport v-if="active != null && sources.length" to="body">
    <div class="preview" @touchstart.capture="startSwipe" @touchend="endSwipe" @touchcancel="cancelSwipe">
      <el-image-viewer ref="viewer" :url-list="sources" :initial-index="active" hide-on-click-modal
        :show-progress="sources.length > 1" @switch="active = $event" @close="active = undefined" />
    </div>
  </Teleport>
</template>

<style scoped>
.gallery-image { cursor: zoom-in; }
.gallery-image:focus-within { outline: 2px solid var(--color-brand); outline-offset: 2px; }
.preview :deep(.el-image-viewer__img) { touch-action: none; }
</style>
