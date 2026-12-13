<script setup lang="ts">
import { onMounted, onScopeDispose, ref, watch } from 'vue'

const props = withDefaults(defineProps<{ text: string; label: string; lines?: number }>(), { lines: 4 })
const paragraph = ref<HTMLParagraphElement>()
const expanded = ref(false)
const overflows = ref(false)

function measure() {
  const element = paragraph.value
  if (element && !expanded.value) overflows.value = element.scrollHeight > element.clientHeight + 1
}

const observer = new ResizeObserver(measure)
onMounted(() => { if (paragraph.value) observer.observe(paragraph.value) })
onScopeDispose(() => observer.disconnect())
watch(() => props.text, () => { expanded.value = false })
watch([() => props.text, expanded], measure, { flush: 'post' })
</script>

<template>
  <div>
    <p ref="paragraph" class="preserve-lines" :class="{ clipped: !expanded }">{{ text }}</p>
    <el-button v-if="overflows" link type="primary" :aria-expanded="expanded" @click="expanded = !expanded">
      {{ expanded ? '收起' : '展开' }}{{ label }}
    </el-button>
  </div>
</template>

<style scoped>
p { margin: 0; line-height: 1.75; overflow-wrap: anywhere; }
.clipped { display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: v-bind(lines); overflow: hidden; }
</style>
