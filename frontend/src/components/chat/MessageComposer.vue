<script setup lang="ts">
import { ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { Send } from '@lucide/vue'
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

function handleKeydown(event: Event | KeyboardEvent) {
  if (event instanceof KeyboardEvent && (event.ctrlKey || event.metaKey) && event.key === 'Enter') {
    event.preventDefault()
    void sendText()
  }
}
</script>

<template>
  <el-alert v-if="blocked" type="warning" title="你已将对方拉黑，解除拉黑后可继续沟通" :closable="false" />
  <div v-else class="composer">
    <div v-if="context" class="composer__context">
      <el-tag closable @close="$emit('clearContext')">关联{{ context.type === 'POST' ? '帖子' : '任务' }} #{{ context.id }}</el-tag>
    </div>
    <el-form ref="form" :model="data" :rules="rules" @submit.prevent="sendText">
      <el-form-item prop="content" class="composer__field">
        <el-input
          v-model="data.content"
          type="textarea"
          :rows="2"
          resize="none"
          maxlength="2000"
          placeholder="输入消息…（Ctrl + Enter 快捷发送）"
          @input="$emit('typing', $event)"
          @keydown="handleKeydown"
        />
      </el-form-item>
      <div class="composer__bar">
        <div class="actions">
          <ImagePicker ref="picker" v-model="files" />
          <el-button v-if="files.length" size="small" :loading="busy" @click="sendImage">发送所选图片</el-button>
        </div>
        <div class="actions">
          <span class="composer__hint mono muted">Ctrl + Enter</span>
          <el-button type="primary" size="small" native-type="submit" :loading="busy">
            <Send :size="13" style="margin-right: 4px" aria-hidden="true" />
            发送
          </el-button>
        </div>
      </div>
    </el-form>
  </div>
</template>

<style scoped>
.composer {
  display: grid;
  gap: 8px;
}

.composer__field {
  margin-bottom: 8px;
}

.composer__bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.composer__hint {
  font-size: var(--font-size-xs);
}
</style>
