import { codePointCount } from '../business/format'

export const passwordHint = '8～32 位，含英文和数字，可用半角符号'

export function emailError(email: string): string {
  if (email.length > 120 || !/^[^\s@]+@[^\s@.]+(?:\.[^\s@.]+)+$/u.test(email)) return '请输入有效邮箱'
  return ''
}

export function passwordError(password: string, again: string): string {
  if (!/^(?=.*[A-Za-z])(?=.*[0-9])[!-~]{8,32}$/.test(password)) return passwordHint
  return again === password ? '' : '两次输入的密码不一致'
}

export function nicknameError(name: string): string {
  return codePointCount(name) > 20 || name.trim() !== name || /\p{Cc}/u.test(name)
    ? '昵称最多 20 字，首尾不能有空白' : ''
}
