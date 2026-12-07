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
const titles = { login: '登录 CampusBridge', register: '注册账号', reset: '找回密码' }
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
    <img src="/auth-left.png" alt="" class="auth-image" />
    <el-card class="form-panel">
      <h1 class="section-title">{{ titles[mode] }}</h1>
      <el-form ref="form" :model="values" label-position="top" @submit.prevent="submit">
        <el-form-item label="邮箱" prop="email" :rules="emailRules">
          <el-input v-model.trim="values.email" type="email" maxlength="120" autocomplete="username" />
        </el-form-item>
        <el-form-item v-if="mode !== 'login'" label="邮箱验证码" prop="code" :rules="codeRules">
          <EmailCodeField :key="mode" v-model="values.code" :send="sendCode" />
        </el-form-item>
        <el-form-item v-if="mode === 'register'" label="昵称" prop="nickname" :rules="nicknameRules">
          <el-input v-model.trim="values.nickname" maxlength="20" autocomplete="nickname" />
        </el-form-item>
        <el-form-item :label="mode === 'reset' ? '新密码' : '密码'" prop="password" :rules="mode === 'login' ? loginPasswordRules : passwordRules">
          <el-input v-model="values.password" type="password" show-password :autocomplete="mode === 'login' ? 'current-password' : 'new-password'" />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="busy">{{ mode === 'login' ? '登录' : mode === 'register' ? '注册' : '重置密码' }}</el-button>
      </el-form>
      <div class="actions auth-links">
        <template v-if="mode === 'login'">
          <router-link :to="{ name: 'register', query: route.query }">注册账号</router-link>
          <router-link :to="{ name: 'reset-password', query: route.query }">忘记密码</router-link>
        </template>
        <router-link v-else :to="backToLogin">返回登录</router-link>
        <router-link to="/">浏览公开内容</router-link>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.auth-layout { display: grid; grid-template-columns: 1fr 1fr; gap: 24px; align-items: center; }
.auth-image { width: 100%; max-height: 540px; object-fit: cover; border-radius: var(--radius-card); }
@media (max-width: 720px) {
  .auth-layout { grid-template-columns: 1fr; }
  .auth-image { display: none; }
}
.auth-links { margin-top: 16px; }
</style>
