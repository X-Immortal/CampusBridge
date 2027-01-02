<script lang="ts">
import { shallowRef } from 'vue'
import type { SmoothMarkdownStreamOptions } from 'markstream-vue'
import 'markstream-vue/index.css'
import 'katex/dist/katex.min.css'

// 进入助手页时开始加载，加载期间或失败时仍可直接阅读正文。
const MarkdownRender = shallowRef<typeof import('markstream-vue').default>()
void Promise.all([
  import('markstream-vue'), import('./AgentMarkdownLink.vue'), import('./AgentMarkdownParagraph.vue'), import('./AgentMarkdownImage.vue')
]).then(([markdown, link, paragraph, image]) => {
  markdown.setCustomComponents('agent', { link: link.default, paragraph: paragraph.default, image: image.default })
  MarkdownRender.value = markdown.default
}).catch(() => {})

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
import AgentCopyButton from './AgentCopyButton.vue'

const props = defineProps<{ content: string; streaming: boolean; immediate: boolean; copyable: boolean }>()
// 历史正文直接显示。实时回复收到结束事件后，让渲染器平滑显示余下的文字。
const live = props.streaming
const smooth = computed(() => live && !props.immediate)
// 中断时保留未闭合链接的加载态，避免 Markdown 将截断的地址作为正文显示。
const final = computed(() => !props.streaming && !/\]\(cb:[^\s)]*$/i.test(props.content))
const plain = computed(() => props.content.replace(/!?\[([^\]\n]*)\]\(cb:[^)\s]*(?:\)|$)/gi, '$1'))
</script>

<template>
  <MarkdownRender v-if="MarkdownRender" mode="chat" :class="{ live }" custom-id="agent" html-policy="escape" :content="content" :final="final"
    :smooth-streaming="smooth" :smooth-streaming-options="pacing" :fade="smooth" />
  <span v-else class="plain">{{ plain }}</span>
  <AgentCopyButton v-if="copyable && plain" :text="plain" />
</template>

<style scoped>
.plain { white-space: pre-wrap; }
@media (prefers-reduced-motion: no-preference) {
  .live :deep(.agent-surface) { animation: reveal 160ms ease-out; }
  @keyframes reveal { from { opacity: 0; } to { opacity: 1; } }
}
</style>
