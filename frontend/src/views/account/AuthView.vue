<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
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
const titles = { login: '欢迎回到 CampusBridge', register: '创建校园互助账号', reset: '重置登录密码' }
const subtitles = {
  login: '使用已注册邮箱登录，参与校园互助与社区讨论',
  register: '验证邮箱即可加入，实名认证后自动获得 100 初始积分',
  reset: '输入注册邮箱并通过验证码设置新密码'
}
const loginPasswordRules = [{ required: true, message: '请输入密码' }]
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

async function submit() {
  if (!(await form.value?.validate().catch(() => false))) return
  const { email, password, code, nickname } = values
  if (props.mode === 'login') {
    if (await run(() => session.login({ email, password }))) await router.replace(safeRedirect(route.query.redirect))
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
  <div class="auth-layout">
    <section class="auth-card">
      <div class="auth-card__brand">
        <span class="auth-card__mark" aria-hidden="true">
          <svg viewBox="0 0 28 28" width="28" height="28" fill="none">
            <rect width="28" height="28" rx="6" fill="currentColor" />
            <path d="M7.5 19.5V11.2L14 7.5L20.5 11.2V19.5" stroke="#fff" stroke-width="1.9" stroke-linejoin="round" />
            <path d="M11 19.5V14.8C11 13.4 12.3 12.3 14 12.3C15.7 12.3 17 13.4 17 14.8V19.5" stroke="#fff" stroke-width="1.9" stroke-linecap="round" />
          </svg>
        </span>
        <span class="auth-card__brand-name">CampusBridge</span>
      </div>

      <div v-if="mode !== 'reset'" class="auth-mode-tabs" role="tablist" aria-label="认证方式">
        <router-link
          class="auth-mode-tab"
          :class="{ 'is-active': mode === 'login' }"
          :to="{ name: 'login', query: route.query }"
        >
          账号登录
        </router-link>
        <router-link
          class="auth-mode-tab"
          :class="{ 'is-active': mode === 'register' }"
          :to="{ name: 'register', query: route.query }"
        >
          注册新账号
        </router-link>
      </div>

      <div class="auth-panel__head">
        <h1 class="auth-panel__title">{{ titles[mode] }}</h1>
        <p class="page-subtitle">{{ subtitles[mode] }}</p>
      </div>

      <el-form ref="form" :model="values" label-position="top" @submit.prevent="submit">
        <el-form-item label="邮箱" prop="email" :rules="emailRules">
          <el-input v-model.trim="values.email" type="email" maxlength="120" autocomplete="username" placeholder="name@campusbridge.test" />
        </el-form-item>
        <el-form-item v-if="mode !== 'login'" label="邮箱验证码" prop="code" :rules="codeRules">
          <EmailCodeField :key="mode" v-model="values.code" :send="sendCode" />
        </el-form-item>
        <el-form-item v-if="mode === 'register'" label="昵称（选填）" prop="nickname" :rules="nicknameRules">
          <el-input v-model.trim="values.nickname" maxlength="20" autocomplete="nickname" placeholder="未填将自动生成默认昵称" />
        </el-form-item>
        <el-form-item :label="mode === 'reset' ? '新密码' : '密码'" prop="password" :rules="mode === 'login' ? loginPasswordRules : passwordRules">
          <el-input v-model="values.password" type="password" show-password :autocomplete="mode === 'login' ? 'current-password' : 'new-password'" placeholder="请输入密码" />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="busy" class="auth-submit">
          {{ mode === 'login' ? '登录' : mode === 'register' ? '注册账号' : '重置密码' }}
        </el-button>
      </el-form>

      <div class="auth-links">
        <router-link v-if="mode === 'login'" class="auth-link" :to="{ name: 'reset-password', query: route.query }">忘记密码</router-link>
        <router-link v-else class="auth-link" :to="backToLogin">返回登录</router-link>
        <router-link class="auth-link auth-link--muted" to="/">先逛逛广场</router-link>
      </div>
    </section>
  </div>
</template>

<style scoped>
.auth-layout {
  display: grid;
  place-items: center;
  min-height: calc(100vh - var(--header-height) - 160px);
  padding-block: 20px;
}

.auth-card {
  width: min(100%, 440px);
  display: grid;
  gap: 18px;
  padding: clamp(24px, 4vw, 34px);
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-modal);
  box-shadow: var(--shadow-card);
}

.auth-card__brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.auth-card__mark {
  display: inline-flex;
  color: var(--color-brand);
}

.auth-card__brand-name {
  font-size: 1.04rem;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--color-text);
}

.auth-mode-tabs {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 4px;
  padding: 3px;
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
}

.auth-mode-tab {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 34px;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text-secondary);
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  transition: background-color var(--transition-fast), color var(--transition-fast),
    border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.auth-mode-tab:hover {
  color: var(--color-text);
}

.auth-mode-tab.is-active {
  background: var(--color-surface);
  color: var(--color-brand);
  box-shadow: var(--shadow-xs);
}

:root[data-style='retro'] .auth-mode-tab.is-active {
  border-color: var(--color-border-ink);
}

.auth-panel__head {
  display: grid;
  gap: 4px;
}

.auth-panel__title {
  margin: 0;
  font-size: var(--font-size-xl);
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--color-text);
}

.auth-submit {
  width: 100%;
  height: 40px;
  margin-top: 6px;
}

.auth-links {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-top: 14px;
  border-top: 1px solid var(--color-border-soft);
  font-size: var(--font-size-sm);
}

.auth-link {
  color: var(--color-brand);
  font-weight: 600;
}

.auth-link:hover {
  color: var(--color-brand-hover);
  text-decoration: underline;
  text-underline-offset: 3px;
}

.auth-link--muted {
  color: var(--color-text-muted);
  font-weight: 500;
}
</style>
