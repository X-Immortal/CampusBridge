export const IMAGE_TYPES = ['image/png', 'image/jpeg', 'image/webp']
export const MAX_IMAGE_SIZE = 5 * 1024 * 1024

export function validateImage(file) {
  if (!file || !IMAGE_TYPES.includes(file.type)) throw new Error('请选择 PNG、JPEG 或 WebP 图片。')
  if (!file.size || file.size > MAX_IMAGE_SIZE) throw new Error('每张图片须大于 0 字节且不超过 5MB。')
}

export function businessImageBody(data, files = []) {
  if (!files.length) return data
  files.forEach(validateImage)
  const form = new FormData()
  form.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }))
  files.forEach(file => form.append('files', file))
  return form
}

export function imagePreview(file) {
  validateImage(file)
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve(String(reader.result || ''))
    reader.onerror = () => reject(new Error('图片读取失败，请重新选择。'))
    reader.readAsDataURL(file)
  })
}

export async function fetchBusinessImage(src, token, { signal, requireAuth = true } = {}) {
  const url = new URL(src, window.location.origin)
  if (url.origin !== window.location.origin || !url.pathname.startsWith('/api/v1/')) {
    throw new Error('图片地址无效。')
  }
  if (requireAuth && !token) throw new Error('请登录后查看图片。')
  const response = await fetch(url.href, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
    cache: 'no-store',
    signal
  })
  if (!response.ok) throw new Error(response.status === 403 || response.status === 401
    ? '无权查看图片。' : '图片读取失败。')
  return response.blob()
}
