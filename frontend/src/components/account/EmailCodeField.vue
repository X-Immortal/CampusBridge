<script setup lang="ts">
import { onScopeDispose, ref } from 'vue'
import { ApiError } from '@/api/http'
import { useAction } from '@/composables/useRequest'

const props = withDefaults(defineProps<{
  send: () => Promise<unknown>
  autocomplete?: string
  validateEvent?: boolean
  validateEmail?: () => Promise<boolean>
}>(), { validateEvent: true })
const code = defineModel<string>({ required: true })
const remaining = ref(0)
const { busy, run } = useAction()
let timer: ReturnType<typeof setInterval> | undefined

function countDown(seconds: number) {
  clearInterval(timer)
  const end = Date.now() + seconds * 1000
  remaining.value = seconds
  timer = setInterval(() => {
    remaining.value = Math.max(0, Math.ceil((end - Date.now()) / 1000))
    if (!remaining.value) clearInterval(timer)
  }, 1000)
}

async function sendCode() {
  if (props.validateEmail && !(await props.validateEmail())) return
  await run(async () => {
    try {
      await props.send()
      countDown(60)
    } catch (error) {
      if (error instanceof ApiError && error.retryAfter) countDown(error.retryAfter)
      throw error
    }
  }, '验证码已发送')
}

onScopeDispose(() => clearInterval(timer))
</script>

<template>
  <div class="code-field">
    <el-input
      v-model.trim="code"
      :validate-event="validateEvent"
      maxlength="6"
      inputmode="numeric"
      placeholder="6 位数字验证码"
      :autocomplete="autocomplete ?? 'one-time-code'"
    />
    <el-button :disabled="remaining > 0" :loading="busy" @click="sendCode">
      {{ remaining ? `${remaining}s 重发` : '发送验证码' }}
    </el-button>
  </div>
</template>

<style scoped>
.code-field {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 10px;
  width: 100%;
}
</style>
