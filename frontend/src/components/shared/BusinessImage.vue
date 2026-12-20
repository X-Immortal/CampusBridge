<script setup lang="ts">
import { computed, ref, toRef, watch } from 'vue'
import { getBusinessImage } from '@/api/http'
import { useSessionStore } from '@/stores/session'

const props = withDefaults(defineProps<{
  src?: string | null
  alt?: string
  preview?: boolean
  fit?: 'cover' | 'contain' | 'scale-down'
  /** 公开可读的图片交给浏览器直接加载，可缓存、可懒加载；失败时再退回带凭据的取法。 */
  direct?: boolean
  lazy?: boolean
}>(), {
  alt: '业务图片', preview: true, fit: 'cover', direct: false, lazy: true
})
const session = useSessionStore()
const objectUrl = ref('')
const loading = ref(false)
/** 直连失败（例如待审核帖子的图片只对作者开放）后改为带凭据取。 */
const fallback = ref(false)
const viaBlob = computed(() => !props.direct || fallback.value)

watch([() => props.src, () => props.direct], () => { fallback.value = false })

watch([() => props.src, viaBlob, () => session.identity?.id], async ([src, useBlob], _, cleanup) => {
  const controller = new AbortController()
  let previousUrl = ''
  cleanup(() => {
    controller.abort()
    if (previousUrl) URL.revokeObjectURL(previousUrl)
  })
  objectUrl.value = ''
  loading.value = false
  if (!src || !useBlob) return
  loading.value = true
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

const source = computed(() => (viaBlob.value ? objectUrl.value : props.src) || undefined)
defineExpose({ original: toRef(props, 'src'), source })

function onError() {
  if (props.direct && !fallback.value) fallback.value = true
}
</script>

<template>
  <el-image
    :src="source"
    :alt="props.alt"
    :preview-src-list="props.preview && source ? [source] : []"
    :preview-teleported="true"
    hide-on-click-modal
    :fit="props.fit"
    :lazy="props.direct && !fallback && props.lazy"
    @error="onError"
  >
    <template #error>
      <span class="muted">{{ loading ? '加载中' : '图片不可用' }}</span>
    </template>
  </el-image>
</template>
