import type { FormItemRule } from 'element-plus'

export const emailRules: FormItemRule[] = [
  { required: true, message: '请输入邮箱' },
  { type: 'email', message: '请输入有效邮箱' },
  { max: 120, message: '邮箱最多 120 字符' }
]
export const codeRules: FormItemRule[] = [{ required: true, pattern: /^[0-9]{6}$/, message: '请输入六位验证码' }]
export const passwordHint = '8～32 位，含英文和数字，可用半角符号'
export const passwordRules: FormItemRule[] = [
  { required: true, pattern: /^(?=.*[A-Za-z])(?=.*[0-9])[!-~]{8,32}$/, message: passwordHint }
]
export function passwordConfirmation(password: () => string): FormItemRule[] {
  return [
    { required: true, message: '请再次输入密码' },
    { validator: (_, value: string) => value === password(), message: '两次输入的密码不一致' }
  ]
}
export function countCodePoints(value: string) {
  return [...value].length
}
export const nicknameRules: FormItemRule[] = [
  { max: 20, pattern: /^(?!\s)(?![\s\S]*\s$)[^\p{Cc}]+$/u, message: '昵称最多 20 字，首尾不能有空白' }
]

const imageTypes = ['image/png', 'image/jpeg', 'image/webp']
export const imageAccept = imageTypes.join(',')

export function imageError(file: File) {
  if (!imageTypes.includes(file.type)) return '请选择 PNG、JPEG 或 WebP 图片'
  if (file.size > 5 * 1024 * 1024) return '单张图片不能超过 5 MB'
}
