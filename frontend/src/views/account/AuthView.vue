<script setup lang="ts">
import { ApiError } from '@/api/http'
import { computed, nextTick, onUnmounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { FormInstance, FormItemRule, InputInstance } from 'element-plus'
import {
  confirmPasswordReset, confirmRegistration, sendRegistrationCode, sendResetCode, verifyRegistrationCode, verifyResetCode
} from '@/api/auth'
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
const values = reactive({ email: '', code: '', password: '', confirmPassword: '', nickname: '' })
const passwordInput = ref<InputInstance>()
const verificationToken = ref('')
const stage = computed(() => props.mode !== 'login' && !verificationToken.value ? 'verify' : props.mode)
const submitLabels = { login: '登录', register: '注册', verify: '下一步', reset: '重置密码' }
const loginPasswordRules = [{ required: true, message: '请输入密码' }]
const confirmPasswordRules: FormItemRule[] = [
  { required: true, message: '请再次输入密码' },
  { validator: (_, value: string) => value === values.password, message: '两次输入的密码不一致' }
]

const backToLogin = computed(() => ({ name: 'login', query: route.query }))
const { busy, run } = useAction()

function clearCredentials() {
  verificationToken.value = ''
  values.password = ''
  values.confirmPassword = ''
  values.code = ''
}
watch(() => props.mode, () => {
  clearCredentials()
  values.nickname = ''
})

function checkPasswordMatch() {
  if (values.password && values.confirmPassword) {
    void form.value?.validateField('confirmPassword').catch(() => false)
  }
}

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

async function verifyEmail() {
  const currentForm = form.value
  const { email, code } = values
  const token = props.mode === 'register'
    ? (await verifyRegistrationCode({ email, code })).registrationToken
    : (await verifyResetCode({ email, code })).resetToken
  if (form.value !== currentForm) return
  values.code = ''
  verificationToken.value = token
}

async function confirmAccountAction() {
  const { email, password, nickname } = values
  const token = verificationToken.value
  try {
    if (props.mode === 'register') {
      await confirmRegistration({ email, registrationToken: token, password, nickname: nickname || undefined })
    } else {
      await confirmPasswordReset({ email, resetToken: token, newPassword: password })
    }
  } catch (error) {
    if (error instanceof ApiError && (error.code === 'INVALID_REGISTRATION_TOKEN' ||
      error.code === 'INVALID_PASSWORD_RESET_TOKEN' || error.code === 'EMAIL_ALREADY_EXISTS')) {
      clearCredentials()
    }
    throw error
  }
}

async function submit() {
  if (busy.value || (props.mode === 'login' && remaining.value)) return
  const currentForm = form.value
  if (!(await currentForm?.validate().catch(() => false)) || form.value !== currentForm) return
  if (props.mode === 'login') {
    const { email, password } = values
    if (await run(() => login(email, password))) {
      const requested = safeRedirect(route.query.redirect, '')
      if (session.isAdmin && router.hasRoute('admin-dashboard')) {
        await router.replace(requested.startsWith('/admin') ? requested : { name: 'admin-dashboard' })
      } else {
        await router.replace(requested || '/')
      }
    }
  } else if (stage.value === 'verify') {
    if (await run(verifyEmail)) {
      await nextTick()
      if (verificationToken.value) passwordInput.value?.focus()
    }
  } else {
    const message = props.mode === 'register' ? '注册成功，请登录' : '密码已重置，请重新登录'
    if (await run(confirmAccountAction, message) && form.value === currentForm) {
      if (props.mode === 'reset') session.clear()
      await router.replace(backToLogin.value)
    }
  }
}
</script>

<template>
  <section class="auth-panel" aria-labelledby="auth-title">
    <BrandLogo class="auth-logo" />
    <h1 id="auth-title" class="sr-only">{{ stage === 'verify' ? '验证邮箱' : submitLabels[stage] }}</h1>

    <el-form
      :key="mode + stage" ref="form" :model="values" label-position="top" :hide-required-asterisk="mode !== 'register'"
      novalidate :disabled="busy" @submit.prevent="submit"
    >
      <el-form-item v-if="stage === 'login' || stage === 'verify'" label="邮箱" prop="email" :rules="emailRules">
        <el-input
          v-model.trim="values.email" type="email" maxlength="120" autocomplete="username" aria-required="true"
          :validate-event="false" @input="form?.clearValidate('email')"
        />
      </el-form-item>

      <el-form-item v-if="stage === 'verify'" label="邮箱验证码" prop="code" :rules="codeRules">
        <EmailCodeField
          v-model="values.code" :send="sendCode" :validate-email="validateEmail"
          :validate-event="false" @update:model-value="form?.clearValidate('code')"
        />
      </el-form-item>

      <div v-if="stage !== 'verify'" class="password-field" :class="{ 'login-password': mode === 'login' }">
        <el-form-item
          :label="mode === 'reset' ? '新密码' : '密码'" prop="password"
          :rules="mode === 'login' ? loginPasswordRules : passwordRules"
        >
          <el-input
            ref="passwordInput" v-model="values.password" type="password" show-password aria-required="true"
            :autocomplete="mode === 'login' ? 'current-password' : 'new-password'"
            :aria-describedby="mode !== 'login' ? 'password-requirements' : undefined"
            :validate-event="false" @input="form?.clearValidate(['password', 'confirmPassword'])" @blur="checkPasswordMatch"
          />
        </el-form-item>
        <router-link v-if="mode === 'login'" class="forgot-password" :to="{ name: 'reset-password', query: route.query }">
          忘记密码？
        </router-link>
        <span v-else id="password-requirements" class="password-help">8～32 位，含字母和数字</span>
      </div>

      <el-form-item
        v-if="stage === 'register' || stage === 'reset'" :label="mode === 'reset' ? '确认新密码' : '确认密码'"
        prop="confirmPassword" :rules="confirmPasswordRules"
      >
        <el-input
          v-model="values.confirmPassword" type="password" show-password autocomplete="new-password" aria-required="true"
          :validate-event="false" @input="form?.clearValidate('confirmPassword')" @blur="checkPasswordMatch"
        />
      </el-form-item>

      <el-form-item v-if="stage === 'register'" label="昵称" prop="nickname" :rules="nicknameRules">
        <el-input
          v-model.trim="values.nickname" maxlength="20" autocomplete="nickname"
          :validate-event="false" @input="form?.clearValidate('nickname')"
        />
      </el-form-item>

      <el-button type="primary" native-type="submit" :loading="busy" :disabled="mode === 'login' && remaining > 0" class="auth-submit">
        {{ mode === 'login' && remaining ? remaining + ' 秒后重试' : submitLabels[stage] }}
      </el-button>
    </el-form>

    <p class="auth-alternative">
      <template v-if="mode === 'login'">
        还没有账号？<router-link :to="{ name: 'register', query: route.query }">注册</router-link>
      </template>
      <template v-else-if="mode === 'register'">
        已有账号？<router-link :to="backToLogin">登录</router-link>
      </template>
      <template v-else>
        想起密码了？<router-link :to="backToLogin">返回登录</router-link>
      </template>
    </p>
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

.auth-alternative {
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 12px 0 -8px;
  color: var(--color-text-secondary);
  font-size: 0.875rem;
}
.auth-alternative a {
  padding: 0 4px;
  line-height: 32px;
  font-weight: 600;
}
a { color: var(--color-brand); }
a:hover { text-decoration: underline; text-underline-offset: 4px; }

.auth-panel :deep(.el-form-item) { margin-bottom: 24px; }
.auth-panel :deep(.el-form-item__label) { position: relative; font-size: var(--font-size-base); }
.auth-panel :deep(.el-form-item__label::before) { position: absolute; right: 100%; }
.auth-panel :deep(.el-form-item__error) { line-height: 1.3; }
.auth-panel :deep(.code-field .el-button) { height: var(--el-component-size); }

.password-field { position: relative; }
.login-password {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  margin-bottom: 10px;
}
.auth-panel .login-password :deep(.el-form-item) { margin-bottom: 0; }
.login-password :deep(.el-form-item__error) { line-height: 26px; padding-top: 3px; }
.forgot-password {
  justify-self: end;
  margin-top: 3px;
  line-height: 26px;
  font-size: 0.875rem;
  color: var(--color-text-secondary);
}
.forgot-password:is(:hover, :focus-visible) { color: var(--color-brand); }
.password-help {
  color: var(--color-text-secondary);
  position: absolute;
  top: 0;
  right: 0;
  line-height: 22px;
  font-size: 0.875rem;
}
.password-field:not(:focus-within) .password-help,
.password-field .is-error + .password-help { visibility: hidden; }

.auth-submit {
  width: 100%;
  height: 42px;
  margin-top: 4px;
  font-size: var(--font-size-base);
}

@media (max-width: 520px), (max-height: 740px) {
  .auth-panel { padding: 22px 20px; }
  .auth-logo { --brand-logo-scale: 1.05; margin: 4px auto 20px; }
}

@media (max-height: 800px) {
  .auth-panel :deep(.el-form-item) { margin-bottom: 20px; }
  .auth-panel :deep(.el-form-item__label) { margin-bottom: 5px; }
}

@media (max-height: 720px) {
  .auth-panel { --el-component-size: 36px; }
  .auth-logo { margin-bottom: 14px; }
}
</style>
