<script setup lang="ts">
import { MessageCircle } from '@lucide/vue'
import { useStartChat } from '@/composables/useStartChat'
import type { ChatSource } from '@/composables/useChatTitles'
import { useAction } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'

const props = withDefaults(defineProps<{
  peerId?: string
  source?: ChatSource
  size?: 'small' | 'default' | 'large'
  link?: boolean
}>(), {
  size: 'default',
  link: false
})
const session = useSessionStore()
const { busy, run } = useAction()
const startChat = useStartChat(run)
</script>

<template>
  <el-button
    v-if="peerId && peerId !== session.identity?.id"
    :size="props.size"
    :link="props.link"
    :loading="busy"
    @click="startChat(peerId, source)"
  >
    <MessageCircle :size="props.size === 'small' ? 13 : 14" style="margin-right: 4px" aria-hidden="true" />
    私信
  </el-button>
</template>
