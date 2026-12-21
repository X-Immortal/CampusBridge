<script lang="ts">
import { reactive } from 'vue'

// 仅在当前标签页保留重发时间，切换表单或改回原地址时沿用剩余时间。
const deadlines = reactive(new Map<string, number>())
function remember(key: string, seconds: number) {
  const end = Date.now() + seconds * 1000
  deadlines.set(key, end)
  setTimeout(() => {
    if (deadlines.get(key) === end) deadlines.delete(key)
  }, seconds * 1000)
}
</script>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { notify } from '@/composables/notify'
import { ApiError } from '@/api/http'
import { useAction } from '@/composables/useRequest'

const props = defineProps<{
  email: string
  purpose: 'register' | 'reset' | 'change'
  send: (body: { email: string }) => Promise<void>
  validateEmail: () => Promise<boolean>
}>()
const code = defineModel<string>({ required: true })
const remaining = ref(0)
const { busy, run } = useAction()
const key = computed(() => props.purpose + ':' + props.email.trim().toLowerCase())
const sentTo = ref('')
watch(key, () => {
  code.value = ''
  sentTo.value = ''
})
watch(sentTo, (target, _, cleanup) => {
  if (!target) return
  const message = notify('success', '验证码已发送')
  cleanup(() => message.close())
})
watch(() => deadlines.get(key.value), (end, _, cleanup) => {
  const update = () => { remaining.value = end ? Math.max(0, Math.ceil((end - Date.now()) / 1000)) : 0 }
  update()
  if (!remaining.value) return
  const timer = setInterval(update, 1000)
  cleanup(() => clearInterval(timer))
}, { immediate: true })

async function sendCode() {
  const target = key.value
  if (remaining.value || !(await props.validateEmail()) || target !== key.value) return
  sentTo.value = ''
  const sent = await run(async () => {
    try {
      await props.send({ email: props.email })
      remember(target, 60)
    } catch (error) {
      if (error instanceof ApiError && error.retryAfter) remember(target, error.retryAfter)
      throw error
    }
  })
  if (sent && target === key.value) sentTo.value = target
}
</script>

<template>
  <div class="code-field">
    <el-input
      v-model.trim="code"
      :validate-event="false"
      maxlength="6"
      inputmode="numeric"
      aria-required="true"
      autocomplete="one-time-code"
    />
    <el-button :disabled="remaining > 0" :loading="busy" @click="sendCode">
      {{ remaining ? `${remaining} 秒后重发` : '发送验证码' }}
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
