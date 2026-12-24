<script setup lang="ts">
import { useId, useTemplateRef } from 'vue'
import { useFormItem } from 'element-plus'
import { passwordConfirmation, passwordHint, passwordRules } from '@/constants/validation'

defineProps<{ label: '密码' | '新密码' }>()
const password = defineModel<string>('password', { required: true })
const confirmPassword = defineModel<string>('confirmPassword', { required: true })
const { form } = useFormItem()
const input = useTemplateRef('input')
const hint = useId()
const confirmationRules = passwordConfirmation(() => password.value)

function checkPasswordMatch() {
  if (password.value && confirmPassword.value) {
    void form?.validateField('confirmPassword').catch(() => false)
  }
}

defineExpose({ focus: () => input.value?.focus() })
</script>

<template>
  <div class="password-field">
    <el-form-item :label="label" prop="password" :rules="passwordRules">
      <el-input
        ref="input" v-model="password" type="password" show-password autocomplete="new-password"
        aria-required="true" :aria-describedby="hint" :validate-event="false"
        @input="form?.clearValidate(['password', 'confirmPassword'])" @blur="checkPasswordMatch"
      />
    </el-form-item>
    <span :id="hint" class="password-help">{{ passwordHint }}</span>
  </div>
  <el-form-item :label="'确认' + label" prop="confirmPassword" :rules="confirmationRules">
    <el-input
      v-model="confirmPassword" type="password" show-password autocomplete="new-password"
      aria-required="true" :validate-event="false"
      @input="form?.clearValidate('confirmPassword')" @blur="checkPasswordMatch"
    />
  </el-form-item>
</template>

<style scoped>
.password-field { position: relative; }
.password-help {
  color: var(--color-text-secondary);
  position: absolute;
  top: 0;
  right: 0;
  line-height: 22px;
  font-size: min(var(--password-help-size, var(--font-size-sm)), 3.2vw);
}
.password-field:not(:focus-within) .password-help,
.password-field .is-error + .password-help { visibility: hidden; }
</style>
