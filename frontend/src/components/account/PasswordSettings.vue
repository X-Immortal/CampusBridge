<script setup lang="ts">
import ActionWarning from '@/components/shared/ActionWarning.vue'
import { reactive, ref } from 'vue'
import type { FormInstance } from 'element-plus'
import { changePassword } from '@/api/account'
import { passwordConfirmation, passwordRules } from '@/constants/validation'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction } from '@/composables/useRequest'

const emit = defineEmits<{ changed: [] }>()
const form = ref<FormInstance>()
const values = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const confirmPasswordRules = passwordConfirmation(() => values.newPassword)
const { busy, run } = useAction()
useUnsavedChanges(() => Object.values(values).some(value => !!value), () => busy.value)

function checkPasswordMatch() {
  if (values.confirmPassword) void form.value?.validateField('confirmPassword').catch(() => false)
}

async function submit() {
  if (!(await form.value?.validate().catch(() => false))) return
  if (await run(() => changePassword({ oldPassword: values.oldPassword, newPassword: values.newPassword }), '密码已修改')) {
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
    <el-form-item label="新密码" prop="newPassword" :rules="passwordRules" class="new-password">
      <el-input
        v-model="values.newPassword" aria-required="true" type="password" show-password autocomplete="new-password"
        aria-describedby="password-requirements" :validate-event="false"
        @input="form?.clearValidate(['newPassword', 'confirmPassword'])" @blur="checkPasswordMatch"
      />
      <span id="password-requirements">8～32 位，含字母和数字</span>
    </el-form-item>
    <el-form-item label="确认新密码" prop="confirmPassword" :rules="confirmPasswordRules">
      <el-input
        v-model="values.confirmPassword" aria-required="true" type="password" show-password autocomplete="new-password"
        :validate-event="false" @input="form?.clearValidate('confirmPassword')" @blur="checkPasswordMatch"
      />
    </el-form-item>
    <div class="actions">
      <ActionWarning>修改后，其他设备需要重新登录。</ActionWarning>
      <el-button type="primary" native-type="submit" :loading="busy">确认修改</el-button>
    </div>
  </el-form>
</template>

<style scoped>
.new-password { position: relative; }
.new-password :deep(.el-form-item__content) { position: static; }
#password-requirements {
  position: absolute;
  top: 0;
  right: 0;
  line-height: 22px;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}
.new-password:not(:focus-within) #password-requirements { visibility: hidden; }
</style>
