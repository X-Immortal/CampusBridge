<script setup lang="ts">
import { ApiError } from '@/api/http'
import { computed, onUnmounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { FormInstance } from 'element-plus'
import { register, resetPassword, sendRegistrationCode, sendResetCode } from '@/api/auth'
import { useSessionStore } from '@/stores/session'
import { codeRules, emailRules, nicknameRules, passwordRules } from '@/constants/validation'
import { useAction } from '@/composables/useRequest'
import { safeRedirect } from '@/router'
import EmailCodeField from '@/components/account/EmailCodeField.vue'
import BrandLogo from '@/components/shared/BrandLogo.vue'

const props = defineProps<{ mode: 'login' | 'register' | 'reset' }>()
const router = useRouter()
const route = useRoute()
const session = useSessionStore()
const form = ref<FormInstance>()
const values = reactive({ email: '', password: '', code: '', nickname: '' })
const submitLabels = { login: '登录', register: '注册', reset: '重置密码' }
const loginPasswordRules = [{ required: true, message: '请输入密码' }]

const backToLogin = computed(() => ({ name: 'login', query: route.query }))
const { busy, run } = useAction()

watch(() => props.mode, () => {
  values.password = ''
  values.code = ''
  form.value?.clearValidate()
})

async function validateEmail() {
  return form.value?.validateField('email').catch(() => false) ?? false
}

async function sendCode() {
  const send = props.mode === 'register' ? sendRegistrationCode : sendResetCode
  await send({ email: values.email })
}

const remaining = ref(0)
let timer: ReturnType<typeof setInterval> | undefined
onUnmounted(() => clearInterval(timer))
async function login(email: string, password: string) {
  try {
    await session.login({ email, password })
  } catch (cause) {
    if (cause instanceof ApiError && cause.retryAfter) {
      const until = Date.now() + cause.retryAfter * 1000
      remaining.value = cause.retryAfter
      clearInterval(timer)
      timer = setInterval(() => {
        remaining.value = Math.max(0, Math.ceil((until - Date.now()) / 1000))
        if (!remaining.value) clearInterval(timer)
      }, 1000)
    }
    throw cause
  }
}

async function submit() {
  if (props.mode === 'login' && remaining.value) return
  if (!(await form.value?.validate().catch(() => false))) return
  const { email, password, code, nickname } = values
  if (props.mode === 'login') {
    if (await run(() => login(email, password))) {
      const requested = safeRedirect(route.query.redirect, '')
      if (session.isAdmin && router.hasRoute('admin-dashboard')) {
        await router.replace(requested.startsWith('/admin') ? requested : { name: 'admin-dashboard' })
      } else {
        await router.replace(requested || '/')
      }
    }
  } else if (props.mode === 'register') {
    if (await run(() => register({ email, password, code, nickname: nickname || undefined }), '注册成功，请登录')) {
      await router.push(backToLogin.value)
    }
  } else if (await run(() => resetPassword({ email, code, newPassword: password }), '密码已重置，请重新登录')) {
    session.clear()
    await router.push(backToLogin.value)
  }
}
</script>

<template>
  <section class="auth-panel" aria-labelledby="auth-title">
    <BrandLogo class="auth-logo" />
    <h1 v-if="mode === 'login'" id="auth-title" class="sr-only">登录</h1>
    <header v-else>
      <h1 id="auth-title">{{ mode === 'register' ? '注册账号' : '重置密码' }}</h1>
      <router-link :to="backToLogin">返回登录</router-link>
    </header>

    <el-form ref="form" :model="values" label-position="top" hide-required-asterisk novalidate :disabled="busy" @submit.prevent="submit">
      <el-form-item label="邮箱" prop="email" :rules="emailRules">
        <el-input
          v-model.trim="values.email" type="email" maxlength="120" autocomplete="username"
          :validate-event="false" @input="form?.clearValidate('email')"
        />
      </el-form-item>

      <el-form-item v-if="mode !== 'login'" label="邮箱验证码" prop="code" :rules="codeRules">
        <EmailCodeField
          :key="mode" v-model="values.code" :send="sendCode" :validate-email="validateEmail"
          :validate-event="false" @update:model-value="form?.clearValidate('code')"
        />
      </el-form-item>

      <el-form-item v-if="mode === 'register'" label="昵称（留空自动生成）" prop="nickname" :rules="nicknameRules">
        <el-input
          v-model.trim="values.nickname" maxlength="20" autocomplete="nickname"
          :validate-event="false" @input="form?.clearValidate('nickname')"
        />
      </el-form-item>

      <el-form-item :label="mode === 'reset' ? '新密码' : '密码'" prop="password" :rules="mode === 'login' ? loginPasswordRules : passwordRules">
        <el-input
          v-model="values.password" type="password" show-password
          :autocomplete="mode === 'login' ? 'current-password' : 'new-password'"
          :placeholder="mode === 'login' ? '' : '8～32 位，包含字母和数字'"
          :validate-event="false" @input="form?.clearValidate('password')"
        />
      </el-form-item>

      <el-button type="primary" native-type="submit" :loading="busy" :disabled="mode === 'login' && remaining > 0" class="auth-submit">
        {{ mode === 'login' && remaining ? remaining + ' 秒后重试' : submitLabels[mode] }}
      </el-button>
    </el-form>

    <div v-if="mode === 'login'" class="auth-links">
      <router-link :to="{ name: 'reset-password', query: route.query }">忘记密码？</router-link>
      <router-link :to="{ name: 'register', query: route.query }">注册账号</router-link>
    </div>
  </section>
</template>

<style scoped>
.auth-panel {
  --el-component-size: 40px;
  width: min(100%, 432px);
  padding: 30px 32px;
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-modal);
  box-shadow: var(--shadow-card-hover);
}

.auth-logo {
  --brand-logo-scale: 1.15;
  display: flex;
  justify-content: center;
  margin: 3px auto 23px;
}

header, .auth-links {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
header { margin: -4px 0 18px; }
header h1 { margin: 0; font-size: var(--font-size-xl); line-height: 1.4; }
.auth-links { margin: 12px 0 -10px; }
a {
  display: inline-flex;
  align-items: center;
  min-height: 40px;
  color: var(--color-brand);
  font-size: 0.875rem;
  font-weight: 500;
}
a:hover { text-decoration: underline; text-underline-offset: 4px; }

.auth-panel :deep(.el-form-item) { margin-bottom: 24px; }
.auth-panel :deep(.el-form-item__label) { font-size: var(--font-size-base); }
.auth-panel :deep(.el-form-item__error) { line-height: 1.3; }
.auth-panel :deep(.code-field .el-button) { height: var(--el-component-size); }

.auth-submit {
  width: 100%;
  height: 42px;
  margin-top: 4px;
  font-size: var(--font-size-base);
}

@media (max-width: 520px), (max-height: 730px) {
  .auth-panel { padding: 22px 20px; }
  .auth-logo { --brand-logo-scale: 1.05; margin: 4px auto 20px; }
  header { margin-bottom: 12px; }
}
</style>
