<script setup lang="ts">
import { computed, ref, useTemplateRef, watch } from 'vue'
import BusinessImage from '@/components/shared/BusinessImage.vue'

const props = withDefaults(defineProps<{
  images: string[]
  alt: string
  direct?: boolean
  lazy?: boolean
}>(), { lazy: true })
const thumbnails = useTemplateRef<InstanceType<typeof BusinessImage>[]>('thumbnails')
const viewer = useTemplateRef('viewer')
const selected = ref<string>()

// 原图标识固定，缩略图陆续加载时，预览地址和可切换的位置会变化。
const available = computed(() => {
  const loaded = new Map(thumbnails.value?.map(image => [image.original, image.source]))
  return props.images.flatMap(src => {
    const url = loaded.get(src)
    return url ? [{ src, url }] : []
  })
})
const sources = computed(() => available.value.map(image => image.url))
const active = computed(() => selected.value ? available.value.findIndex(image => image.src === selected.value) : -1)

watch(active, index => {
  if (index >= 0) viewer.value?.setActiveItem(index)
}, { flush: 'post' })

function open(src: string) {
  if (available.value.some(image => image.src === src)) selected.value = src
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
  if (!from || !to || active.value < 0 || from.identifier !== to.identifier) return
  const dx = to.clientX - from.clientX
  if (Math.abs(dx) > 48 && Math.abs(dx) > Math.abs(to.clientY - from.clientY) * 1.5) {
    viewer.value?.setActiveItem(active.value + (dx < 0 ? 1 : -1))
  }
}
</script>

<template>
  <BusinessImage
    v-for="(src, index) in images" :key="src" ref="thumbnails" class="gallery-image" :direct="direct"
    :src="src" :alt="images.length === 1 ? alt : alt + ' ' + (index + 1)" :lazy="lazy"
    :preview="false" :fit="images.length === 1 ? 'contain' : 'cover'"
    role="button" tabindex="0" @click="open(src)" @keydown.enter.prevent="open(src)" @keydown.space.prevent="open(src)"
  />
  <Teleport v-if="active >= 0" to="body">
    <div class="preview" @touchstart.capture="startSwipe" @touchend="endSwipe" @touchcancel="cancelSwipe">
      <el-image-viewer ref="viewer" :url-list="sources" :initial-index="active" hide-on-click-modal
        :show-progress="sources.length > 1" @switch="selected = available[$event].src" @close="selected = undefined" />
    </div>
  </Teleport>
</template>

<style scoped>
.gallery-image { cursor: zoom-in; }
.gallery-image:focus-within { outline: 2px solid var(--color-brand); outline-offset: 2px; }
.preview :deep(.el-image-viewer__img) { touch-action: none; }
</style>
