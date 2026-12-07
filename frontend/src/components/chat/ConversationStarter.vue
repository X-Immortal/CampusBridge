<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { createConversation } from '@/api/chat'
import { useAction } from '@/composables/useRequest'
import type { Schema } from '@/api/types'

const dialog = defineModel<boolean>({ required: true })
const router = useRouter()
const form = ref<FormInstance>()
const data = reactive<Partial<Schema<'CreateConversationRequest'>>>({})
const rules: FormRules<typeof data> = {
  peerUserId: [{ required: true, type: 'integer', min: 1, message: '请输入有效的用户编号' }]
}
const { busy, run } = useAction()

async function openConversation() {
  if (!await form.value?.validate().catch(() => false) || !data.peerUserId) return
  await run(async () => {
    const { id } = await createConversation({ peerUserId: data.peerUserId!, initialMessage: data.initialMessage?.trim() || undefined })
    dialog.value = false
    form.value?.resetFields()
    if (id) await router.push({ name: 'conversation-detail', params: { conversationId: id } })
  })
}
</script>

<template>
  <el-dialog v-model="dialog" title="新建私聊" width="min(92vw, 510px)">
    <el-form ref="form" :model="data" :rules="rules" label-position="top" @submit.prevent="openConversation">
      <el-form-item label="对方用户编号" prop="peerUserId">
        <el-input-number v-model="data.peerUserId" :min="1" :max="Number.MAX_SAFE_INTEGER" :precision="0" :controls="false" />
      </el-form-item>
      <el-form-item label="首条消息（选填）" prop="initialMessage">
        <el-input v-model="data.initialMessage" type="textarea" :rows="3" maxlength="2000" show-word-limit />
      </el-form-item>
      <el-button type="primary" native-type="submit" :loading="busy">打开会话</el-button>
    </el-form>
  </el-dialog>
</template>
