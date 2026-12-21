<script setup lang="ts">
import { reactive, ref } from 'vue'
import type { FormInstance } from 'element-plus'
import { confirmEmailChange, sendEmailChangeCode } from '@/api/account'
import { codeRules, emailRules } from '@/constants/validation'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction } from '@/composables/useRequest'
import EmailCodeField from './EmailCodeField.vue'

const emit = defineEmits<{ changed: [] }>()
const form = ref<FormInstance>()
const values = reactive({ email: '', code: '' })
const { busy, run } = useAction()
useUnsavedChanges(() => Object.values(values).some(value => !!value), () => busy.value)

async function validateEmail() {
  return form.value?.validateField('email').catch(() => false) ?? false
}

async function confirm() {
  if (!(await form.value?.validate().catch(() => false))) return
  if (await run(() => confirmEmailChange({ ...values }), '登录邮箱已更换')) {
    form.value?.resetFields()
    emit('changed')
  }
}
</script>

<template>
  <el-form novalidate hide-required-asterisk ref="form" :model="values" :disabled="busy" label-position="top" @submit.prevent="confirm">
    <el-form-item label="新邮箱" prop="email" :rules="emailRules">
      <el-input v-model.trim="values.email" aria-required="true" maxlength="120" type="email" autocomplete="email"
        :validate-event="false" @input="form?.clearValidate('email')" />
    </el-form-item>
    <el-form-item label="新邮箱验证码" prop="code" :rules="codeRules">
      <EmailCodeField
        v-model="values.code" :email="values.email" purpose="change" :send="sendEmailChangeCode"
        :validate-email="validateEmail" @update:model-value="form?.clearValidate('code')"
      />
    </el-form-item>
    <el-button type="primary" native-type="submit" :loading="busy">确认更换</el-button>
  </el-form>
</template>
