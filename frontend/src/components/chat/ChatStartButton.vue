<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
import { createConversation } from '@/api/chat'
import type { Schema } from '@/api/types'
import { useAction } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'

const props = defineProps<{ peerId?: number; context?: Schema<'MessageContext'> }>()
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
    await router.push({ name: 'conversation-detail', params: { conversationId: conversation.id }, query })
  })
}
</script>

<template>
  <el-button v-if="peerId && peerId !== session.identity?.id" :loading="busy" @click="open">发起私聊</el-button>
</template>
