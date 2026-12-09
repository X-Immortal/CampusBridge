<script setup lang="ts">
import { reactive, ref } from 'vue'
import type { FormInstance } from 'element-plus'
import { confirmEmailChange, getCurrentUser, sendEmailChangeCode } from '@/api/account'
import { codeRules, emailRules } from '@/constants/validation'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction, useRequest } from '@/composables/useRequest'
import type { Result } from '@/api/types'
import EmailCodeField from './EmailCodeField.vue'
import LoadState from '@/components/shared/LoadState.vue'

const form = ref<FormInstance>()
const values = reactive({ email: '', code: '' })
const { data: user, loading, error, load } = useRequest<Result<'getCurrentUser'>>()
const { busy, run } = useAction()
useUnsavedChanges(() => Object.values(values).some(value => !!value), () => busy.value)
const reload = () => load(getCurrentUser)
void reload()

async function send() {
  await form.value?.validateField('email').catch(() => { throw new Error('请先填写有效的新邮箱') })
  await sendEmailChangeCode({ email: values.email })
}

async function confirm() {
  if (!(await form.value?.validate().catch(() => false))) return
  if (await run(() => confirmEmailChange({ ...values }), '登录邮箱已更换')) {
    form.value?.resetFields()
    await reload()
  }
}
</script>

<template>
  <LoadState :loading="loading" :error="error" @retry="reload">
    <el-form ref="form" :model="values" :disabled="busy" label-position="top" @submit.prevent="confirm">
      <el-form-item label="当前登录邮箱"><span>{{ user?.email }}</span></el-form-item>
      <el-form-item label="新邮箱" prop="email" :rules="emailRules">
        <el-input v-model.trim="values.email" maxlength="120" type="email" autocomplete="email" />
      </el-form-item>
      <el-form-item label="新邮箱验证码" prop="code" :rules="codeRules">
        <EmailCodeField v-model="values.code" :send="send" />
      </el-form-item>
      <el-button type="primary" native-type="submit" :loading="busy">确认换绑</el-button>
    </el-form>
  </LoadState>
</template>
