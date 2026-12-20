import type { FormItemRule } from 'element-plus'

export const emailRules: FormItemRule[] = [
  { required: true, message: '请输入邮箱' },
  { type: 'email', message: '请输入有效邮箱' },
  { max: 120, message: '邮箱最多 120 字符' }
]
export const codeRules: FormItemRule[] = [{ required: true, pattern: /^[0-9]{6}$/, message: '请输入六位验证码' }]
export const passwordRules: FormItemRule[] = [
  { required: true, pattern: /^(?=.*[A-Za-z])(?=.*[0-9]).{8,32}$/, message: '密码需含字母和数字，长度为 8 至 32 位' }
]
export const nicknameRules: FormItemRule[] = [
  { max: 20, pattern: /^(?!\s)(?!.*\s$)[^\p{Cc}]+$/u, message: '昵称最多 20 字，首尾不能有空白' }
]
