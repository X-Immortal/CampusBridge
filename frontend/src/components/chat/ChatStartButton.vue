<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
import { MessageCircle } from '@lucide/vue'
import { createConversation } from '@/api/chat'
import type { Schema } from '@/api/types'
import { useAction } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'

const props = withDefaults(defineProps<{
  peerId?: number
  context?: Schema<'MessageContext'>
  size?: 'small' | 'default' | 'large'
  link?: boolean
}>(), {
  size: 'default',
  link: false
})
const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const { busy, run } = useAction()

async function open() {
  const peerUserId = props.peerId
  if (!peerUserId) return
  if (!session.identity) {
    if (router.hasRoute('login')) await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  await run(async () => {
    const conversation = await createConversation({ peerUserId })
    if (!conversation.id) return
    const query = props.context ? { contextType: props.context.type, contextId: props.context.id } : undefined
    await router.push({ name: 'message-thread', params: { conversationId: conversation.id }, query })
  })
}
</script>

<template>
  <el-button
    v-if="peerId && peerId !== session.identity?.id"
    :size="props.size"
    :link="props.link"
    :loading="busy"
    @click="open"
  >
    <MessageCircle :size="props.size === 'small' ? 13 : 14" style="margin-right: 4px" aria-hidden="true" />
    <slot>{{ props.link ? '私聊' : '发起私聊' }}</slot>
  </el-button>
</template>
