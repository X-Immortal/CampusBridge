import { request } from './http'
import type { Schema } from './types'

export function csrf() {
  return request<NonNullable<Schema<'ApiResponseString'>['data']>>({ method: 'GET', url: '/auth/csrf', session: false })
}

export function login(data: Schema<'LoginRequest'>) {
  return request<NonNullable<Schema<'ApiResponseLoginView'>['data']>>({ method: 'POST', url: '/auth/login', data, session: false, csrf: true })
}

export function logout() {
  return request<void>({ method: 'POST', url: '/auth/logout', session: false, csrf: true })
}

export function verifyResetCode(data: Schema<'EmailCodeRequest'>) {
  return request<Schema<'PasswordResetView'>>({ method: 'POST', url: '/auth/password/verify-code', data, session: false })
}

export function confirmPasswordReset(data: Schema<'ConfirmPasswordResetRequest'>) {
  return request<void>({ method: 'POST', url: '/auth/password/confirm', data, session: false })
}

export function sendResetCode(data: Schema<'EmailRequest'>) {
  return request<void>({ method: 'POST', url: '/auth/password/send-code', data, session: false })
}

export function refresh() {
  return request<NonNullable<Schema<'ApiResponseLoginView'>['data']>>({ method: 'POST', url: '/auth/refresh', session: false, csrf: true })
}

export function verifyRegistrationCode(data: Schema<'EmailCodeRequest'>) {
  return request<Schema<'RegistrationTokenView'>>({ method: 'POST', url: '/auth/register/verify-code', data, session: false })
}

export function confirmRegistration(data: Schema<'ConfirmRegistrationRequest'>) {
  return request<NonNullable<Schema<'ApiResponseLong'>['data']>>({ method: 'POST', url: '/auth/register/confirm', data, session: false })
}

export function sendRegistrationCode(data: Schema<'EmailRequest'>) {
  return request<void>({ method: 'POST', url: '/auth/register/send-code', data, session: false })
}
