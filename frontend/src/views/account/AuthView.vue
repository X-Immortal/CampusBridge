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
const titles = { login: '登录 CampusBridge', register: '注册校园账号', reset: '找回登录密码' }
const subtitles = {
  login: '使用已注册邮箱登录，参与校园互助与社区讨论',
  register: '填写邮箱获取验证码，几秒内完成账号创建',
  reset: '通过邮箱验证码重设密码'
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
    <div class="auth-visual">
      <img src="/auth-left.png" alt="CampusBridge 校园互助" class="auth-image" />
    </div>
    <el-card class="form-panel auth-card">
      <template #header>
        <div class="auth-card__head">
          <h1 class="panel-heading">{{ titles[mode] }}</h1>
          <p class="page-subtitle">{{ subtitles[mode] }}</p>
        </div>
      </template>

      <el-form ref="form" :model="values" label-position="top" @submit.prevent="submit">
        <el-form-item label="邮箱" prop="email" :rules="emailRules">
          <el-input v-model.trim="values.email" type="email" maxlength="120" autocomplete="username" placeholder="name@example.edu.cn" />
        </el-form-item>
        <el-form-item v-if="mode !== 'login'" label="邮箱验证码" prop="code" :rules="codeRules">
          <EmailCodeField :key="mode" v-model="values.code" :send="sendCode" />
        </el-form-item>
        <el-form-item v-if="mode === 'register'" label="昵称" prop="nickname" :rules="nicknameRules">
          <el-input v-model.trim="values.nickname" maxlength="20" autocomplete="nickname" placeholder="选填，用于校园展示" />
        </el-form-item>
        <el-form-item :label="mode === 'reset' ? '新密码' : '密码'" prop="password" :rules="mode === 'login' ? loginPasswordRules : passwordRules">
          <el-input v-model="values.password" type="password" show-password :autocomplete="mode === 'login' ? 'current-password' : 'new-password'" />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="busy" class="auth-submit">
          {{ mode === 'login' ? '登录' : mode === 'register' ? '注册账号' : '重置密码' }}
        </el-button>
      </el-form>

      <div class="auth-links">
        <template v-if="mode === 'login'">
          <router-link class="auth-link" :to="{ name: 'register', query: route.query }">注册账号</router-link>
          <router-link class="auth-link" :to="{ name: 'reset-password', query: route.query }">忘记密码</router-link>
        </template>
        <router-link v-else class="auth-link" :to="backToLogin">返回登录</router-link>
        <router-link class="auth-link auth-link--muted" to="/">浏览公开内容</router-link>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.auth-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 440px);
  gap: 28px;
  align-items: center;
  padding-block: 16px;
}

.auth-visual {
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
  overflow: hidden;
  background: var(--color-surface);
}

.auth-image {
  display: block;
  width: 100%;
  max-height: 500px;
  object-fit: cover;
}

.auth-card {
  width: 100%;
}

.auth-card__head {
  display: grid;
  gap: 4px;
}

.auth-submit {
  width: 100%;
  margin-top: 4px;
}

.auth-links {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 14px;
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px dashed var(--color-border);
  font-size: var(--font-size-sm);
}

.auth-link {
  color: var(--color-brand);
  font-weight: 600;
}

.auth-link:hover {
  color: var(--color-brand-hover);
}

.auth-link--muted {
  margin-inline-start: auto;
  color: var(--color-text-muted);
  font-weight: 500;
}

@media (max-width: 820px) {
  .auth-layout {
    grid-template-columns: minmax(0, 460px);
    justify-content: center;
  }

  .auth-visual {
    display: none;
  }
}
</style>
