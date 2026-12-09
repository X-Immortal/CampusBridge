<script setup lang="ts">
import { ref, watch } from 'vue'
import { getBusinessImage } from '@/api/http'
import { useSessionStore } from '@/stores/session'

const props = withDefaults(defineProps<{
  src?: string | null
  alt?: string
  preview?: boolean
  fit?: 'cover' | 'contain' | 'scale-down'
}>(), {
  alt: '业务图片', preview: true, fit: 'cover'
})
const session = useSessionStore()
const objectUrl = ref('')
const loading = ref(false)

watch([() => props.src, () => session.identity?.id], async ([src], _, cleanup) => {
  const controller = new AbortController()
  let previousUrl = ''
  cleanup(() => {
    controller.abort()
    if (previousUrl) URL.revokeObjectURL(previousUrl)
  })
  objectUrl.value = ''
  loading.value = Boolean(src)
  if (!src) return
  try {
    const blob = await getBusinessImage(src, controller.signal)
    if (!controller.signal.aborted) {
      previousUrl = URL.createObjectURL(blob)
      objectUrl.value = previousUrl
    }
  } catch {
    // The error slot also covers images the current user can no longer read.
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}, { immediate: true })
</script>

<template>
  <el-image
    :src="objectUrl"
    :alt="props.alt"
    :preview-src-list="props.preview && objectUrl ? [objectUrl] : []"
    :preview-teleported="true"
    :fit="props.fit"
  >
    <template #error>
      <span class="muted">{{ loading ? '加载中' : '图片不可用' }}</span>
    </template>
  </el-image>
</template>
