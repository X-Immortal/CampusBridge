<script lang="ts">
import { shallowRef } from 'vue'
import type { SmoothMarkdownStreamOptions } from 'markstream-vue'
import 'markstream-vue/index.css'

// 进入助手页时开始加载，加载期间或失败时仍可直接阅读正文。
const MarkdownRender = shallowRef<typeof import('markstream-vue').default>()
void import('markstream-vue').then(module => { MarkdownRender.value = module.default }).catch(() => {})

const pacing: SmoothMarkdownStreamOptions = {
  maxCommitFps: 60,
  minCharsPerSecond: 50,
  maxCharsPerSecond: 12000,
  maxCharsPerCommit: 480,
  targetLatencyMs: 180,
  catchUpThreshold: 80,
  catchUpLatencyMs: 90,
  flushOnFinish: false
}
</script>

<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{ content: string; streaming: boolean; immediate: boolean }>()
// 历史正文直接显示。实时回复收到结束事件后，让渲染器平滑显示余下的文字。
const live = props.streaming
const smooth = computed(() => live && !props.immediate)
</script>

<template>
  <MarkdownRender v-if="MarkdownRender" mode="chat" html-policy="escape" :content="content" :final="!streaming"
    :smooth-streaming="smooth" :smooth-streaming-options="pacing" :fade="smooth" />
  <span v-else class="plain">{{ content }}</span>
</template>

<style scoped>
.plain { white-space: pre-wrap; }
</style>
