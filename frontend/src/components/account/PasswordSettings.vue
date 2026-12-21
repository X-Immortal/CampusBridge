<script setup lang="ts">
import ActionWarning from '@/components/shared/ActionWarning.vue'
import { reactive, ref } from 'vue'
import type { FormInstance } from 'element-plus'
import { changePassword } from '@/api/account'
import { passwordRules } from '@/constants/validation'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction } from '@/composables/useRequest'

const emit = defineEmits<{ changed: [] }>()
const form = ref<FormInstance>()
const values = reactive({ oldPassword: '', newPassword: '' })
const { busy, run } = useAction()
useUnsavedChanges(() => Object.values(values).some(value => !!value), () => busy.value)

async function submit() {
  if (!(await form.value?.validate().catch(() => false))) return
  if (await run(() => changePassword({ ...values }), '密码已修改')) {
    form.value?.resetFields()
    emit('changed')
  }
}
</script>

<template>
  <el-form hide-required-asterisk ref="form" :model="values" :disabled="busy" label-position="top" @submit.prevent="submit">
    <el-form-item label="当前密码" prop="oldPassword" :rules="[{ required: true, message: '请输入当前密码' }]">
      <el-input v-model="values.oldPassword" aria-required="true" type="password" show-password autocomplete="current-password" />
    </el-form-item>
    <el-form-item label="新密码" prop="newPassword" :rules="passwordRules">
      <el-input v-model="values.newPassword" aria-required="true" placeholder="8～32 位，包含字母和数字" type="password" show-password autocomplete="new-password" />
    </el-form-item>
    <div class="actions">
      <ActionWarning>修改后，其他设备需要重新登录。</ActionWarning>
      <el-button type="primary" native-type="submit" :loading="busy">确认修改</el-button>
    </div>
  </el-form>
</template>
