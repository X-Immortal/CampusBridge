import { request } from './http'
import type { JsonBody, Result } from './types'

export function login(data: JsonBody<'login'>) {
  return request<Result<'login'>>({ method: 'POST', url: '/auth/login', data, session: false, csrf: true })
}

export function logout() {
  return request<Result<'logout'>>({ method: 'POST', url: '/auth/logout', session: false, csrf: true })
}

export function verifyResetCode(data: JsonBody<'verifyResetCode'>) {
  return request<Result<'verifyResetCode'>>({ method: 'POST', url: '/auth/password/verify-code', data, session: false })
}

export function confirmPasswordReset(data: JsonBody<'confirmPasswordReset'>) {
  return request<Result<'confirmPasswordReset'>>({ method: 'POST', url: '/auth/password/confirm', data, session: false })
}

export function sendResetCode(data: JsonBody<'resetCode'>) {
  return request<Result<'resetCode'>>({ method: 'POST', url: '/auth/password/send-code', data, session: false })
}

export function refresh() {
  return request<Result<'refresh'>>({ method: 'POST', url: '/auth/refresh', session: false, csrf: true })
}

export function verifyRegistrationCode(data: JsonBody<'verifyRegistrationCode'>) {
  return request<Result<'verifyRegistrationCode'>>({ method: 'POST', url: '/auth/register/verify-code', data, session: false })
}

export function confirmRegistration(data: JsonBody<'confirmRegistration'>) {
  return request<Result<'confirmRegistration'>>({ method: 'POST', url: '/auth/register/confirm', data, session: false })
}

export function sendRegistrationCode(data: JsonBody<'registrationCode'>) {
  return request<Result<'registrationCode'>>({ method: 'POST', url: '/auth/register/send-code', data, session: false })
}
