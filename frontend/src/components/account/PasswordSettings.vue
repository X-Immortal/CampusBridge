<script setup lang="ts">
import { reactive, ref } from 'vue'
import type { FormInstance } from 'element-plus'
import { changePassword } from '@/api/account'
import { passwordRules } from '@/constants/validation'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction } from '@/composables/useRequest'

const form = ref<FormInstance>()
const values = reactive({ oldPassword: '', newPassword: '' })
const { busy, run } = useAction()
useUnsavedChanges(() => Object.values(values).some(value => !!value), () => busy.value)

async function submit() {
  if (!(await form.value?.validate().catch(() => false))) return
  if (await run(() => changePassword({ ...values }), '密码已修改')) form.value?.resetFields()
}
</script>

<template>
  <el-form ref="form" :model="values" :disabled="busy" label-position="top" @submit.prevent="submit">
    <el-form-item label="当前密码" prop="oldPassword" :rules="[{ required: true, message: '请输入当前密码' }]">
      <el-input v-model="values.oldPassword" type="password" show-password autocomplete="current-password" />
    </el-form-item>
    <el-form-item label="新密码" prop="newPassword" :rules="passwordRules">
      <el-input v-model="values.newPassword" placeholder="至少 8 位，包含字母与数字" type="password" show-password autocomplete="new-password" />
    </el-form-item>
    <p class="dialog-consequence">修改后，其他设备需要重新登录。</p>
    <el-button type="primary" native-type="submit" :loading="busy">修改密码</el-button>
  </el-form>
</template>
