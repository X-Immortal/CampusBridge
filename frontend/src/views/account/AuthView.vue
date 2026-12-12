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

const props = defineProps<{ mode: 'login' | 'register' | 'reset' }>()
const router = useRouter()
const route = useRoute()
const session = useSessionStore()
const form = ref<FormInstance>()
const values = reactive({ email: '', password: '', code: '', nickname: '' })
const titles = { login: '登录 CampusBridge', register: '创建校园账号', reset: '重置登录密码' }
const submitLabels = { login: '登录', register: '创建账号', reset: '重置密码' }
const loginPasswordRules = [{ required: true, message: '请输入密码' }]
const demoAccounts = [
  { email: 'chenyue@campusbridge.test', label: '陈月 · 发布任务' },
  { email: 'liangfan@campusbridge.test', label: '梁帆 · 接单履约' },
  { email: 'yiran@campusbridge.test', label: '依然 · 等待认证' }
]

function fillDemoAccount(email: string) {
  values.email = email
  values.password = 'password'
  form.value?.clearValidate()
}

const backToLogin = computed(() => ({ name: 'login', query: route.query }))
const { busy, run } = useAction()

watch(() => props.mode, () => {
  values.password = ''
  values.code = ''
  form.value?.clearValidate()
})

async function sendCode() {
  await form.value?.validateField('email').catch(() => { throw new Error('请先填写有效邮箱') })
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
    <div class="auth-heading">
      <h1 id="auth-title">{{ titles[mode] }}</h1>
      <span class="auth-accent" aria-hidden="true">
        <span class="auth-accent__bar auth-accent__bar--brand" />
        <span class="auth-accent__bar auth-accent__bar--gold" />
      </span>
    </div>

    <el-form ref="form" :model="values" label-position="top" hide-required-asterisk :disabled="busy" @submit.prevent="submit">
      <el-form-item label="邮箱" prop="email" :rules="emailRules">
        <el-input v-model.trim="values.email" type="email" maxlength="120" autocomplete="username" placeholder="name@campusbridge.test" />
      </el-form-item>

      <el-form-item v-if="mode !== 'login'" label="邮箱验证码" prop="code" :rules="codeRules">
        <EmailCodeField :key="mode" v-model="values.code" :send="sendCode" />
      </el-form-item>

      <el-form-item v-if="mode === 'register'" label="昵称（选填）" prop="nickname" :rules="nicknameRules">
        <el-input v-model.trim="values.nickname" maxlength="20" autocomplete="nickname" placeholder="未填将自动生成默认昵称" />
      </el-form-item>

      <el-form-item prop="password" :rules="mode === 'login' ? loginPasswordRules : passwordRules">
        <template #label>
          <div class="password-label">
            <span>{{ mode === 'reset' ? '新密码' : '密码' }}</span>
            <router-link v-if="mode === 'login'" class="password-forgot" :to="{ name: 'reset-password', query: route.query }">
              忘记密码？
            </router-link>
          </div>
        </template>
        <el-input
          v-model="values.password"
          type="password"
          show-password
          :autocomplete="mode === 'login' ? 'current-password' : 'new-password'"
          :placeholder="mode === 'login' ? '请输入密码' : '至少 8 位，包含字母与数字'"
        />
      </el-form-item>

      <el-button type="primary" native-type="submit" :loading="busy" :disabled="mode === 'login' && remaining > 0" class="auth-submit">
        {{ mode === 'login' && remaining ? remaining + ' 秒后重试' : submitLabels[mode] }}
      </el-button>
    </el-form>

    <details v-if="mode === 'login'" class="demo-accounts">
      <summary>使用演示账号</summary>
      <div class="demo-accounts__options">
        <el-button v-for="account in demoAccounts" :key="account.email" size="small" :disabled="busy"
          @click="fillDemoAccount(account.email)">
          {{ account.label }}
        </el-button>
      </div>
    </details>

    <p class="auth-alternative">
      <template v-if="mode === 'login'">
        <span>还没有账号？</span>
        <router-link :to="{ name: 'register', query: route.query }">注册</router-link>
      </template>
      <template v-else-if="mode === 'register'">
        <span>已有账号？</span>
        <router-link :to="backToLogin">登录</router-link>
      </template>
      <template v-else>
        <span>想起密码了？</span>
        <router-link :to="backToLogin">返回登录</router-link>
      </template>
    </p>
  </section>
</template>

<style scoped>
.auth-panel {
  width: min(100%, 448px);
  padding: 34px 32px;
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-modal);
  box-shadow: var(--shadow-card);
}

.auth-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 24px;
}

.auth-heading h1 {
  margin: 0;
  font-size: 1.55rem;
  font-weight: 700;
  line-height: 1.3;
  letter-spacing: -0.025em;
  color: var(--color-text);
}

.auth-accent {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  flex-shrink: 0;
}

.auth-accent__bar {
  display: inline-block;
  height: 6px;
  border-radius: var(--radius-xs);
}

.auth-accent__bar--brand {
  width: 24px;
  background: var(--color-brand);
}

.auth-accent__bar--gold {
  width: 10px;
  background: var(--color-gold);
}

.password-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  width: 100%;
}

.auth-panel :deep(.el-form-item__label) {
  width: 100%;
  padding-right: 0;
}

.password-forgot {
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-text-muted);
  transition: color var(--transition-fast);
}

.password-forgot:hover {
  color: var(--color-brand);
  text-decoration: underline;
  text-underline-offset: 3px;
}

.auth-submit {
  width: 100%;
  height: 40px;
  margin-top: 8px;
}

.demo-accounts {
  margin-top: 16px;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.demo-accounts summary {
  cursor: pointer;
}

.demo-accounts__options {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}

.demo-accounts__options .el-button {
  margin: 0;
}

.auth-alternative {
  margin: 22px 0 -4px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border-soft);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  font-size: var(--font-size-sm);
  color: var(--color-text-muted);
}

.auth-alternative a {
  color: var(--color-brand);
  font-weight: 600;
  text-decoration: underline;
  text-underline-offset: 4px;
  transition: color var(--transition-fast);
}

.auth-alternative a:hover {
  color: var(--color-brand-hover);
}

@media (max-width: 640px) {
  .auth-panel {
    padding: 26px 20px;
  }

  .auth-heading h1 {
    font-size: 1.38rem;
  }
}
</style>
