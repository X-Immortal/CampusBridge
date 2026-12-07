<script setup lang="ts">
import { ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { sendImageMessage, sendMessage } from '@/api/chat'
import type { Schema } from '@/api/types'
import ImagePicker from '@/components/shared/ImagePicker.vue'
import { useAction } from '@/composables/useRequest'

const props = defineProps<{ conversationId: number; context?: Schema<'MessageContext'>; blocked?: boolean }>()
const emit = defineEmits<{ sent: [message: Schema<'MessageView'>]; typing: [value: string]; clearContext: [] }>()
const form = ref<FormInstance>()
const data = ref({ content: '' })
const rules: FormRules<{ content: string }> = {
  content: [{ required: true, whitespace: true, max: 2000, message: '请填写消息，最多 2000 字' }]
}
const files = ref<File[]>([])
const picker = ref<InstanceType<typeof ImagePicker>>()
const { busy, run } = useAction()

async function sendText() {
  if (props.blocked || !await form.value?.validate().catch(() => false)) return
  await run(async () => {
    emit('sent', await sendMessage(props.conversationId, { content: data.value.content.trim(), context: props.context }))
    form.value?.resetFields()
    emit('typing', '')
  })
}

async function sendImage() {
  const file = files.value[0]
  if (!file || props.blocked) return
  await run(async () => {
    emit('sent', await sendImageMessage(props.conversationId, file, props.context))
    picker.value?.clear()
  })
}
</script>

<template>
  <el-alert v-if="blocked" type="warning" title="你已将对方拉黑" :closable="false" />
  <div v-else class="stack">
    <div v-if="context">
      <el-tag closable @close="$emit('clearContext')">关联{{ context.type === 'POST' ? '帖子' : '任务' }} #{{ context.id }}</el-tag>
    </div>
    <el-form ref="form" :model="data" :rules="rules" label-position="top" @submit.prevent="sendText">
      <el-form-item label="消息" prop="content">
        <el-input v-model="data.content" type="textarea" :rows="3" maxlength="2000" show-word-limit @input="$emit('typing', $event)" />
      </el-form-item>
      <div class="actions">
        <el-button type="primary" native-type="submit" :loading="busy">发送消息</el-button>
        <ImagePicker ref="picker" v-model="files" />
        <el-button v-if="files.length" :loading="busy" @click="sendImage">发送图片</el-button>
      </div>
    </el-form>
  </div>
</template>
