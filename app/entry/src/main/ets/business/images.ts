import type { UploadFile } from './multipart'

export const maxFileSize = 5 * 1024 * 1024

function format(bytes: Uint8Array): string {
  if (bytes[0] === 255 && bytes[1] === 216 && bytes[2] === 255) return 'jpeg'
  if (bytes[0] === 137 && bytes[1] === 80 && bytes[2] === 78 && bytes[3] === 71) return 'png'
  if (String.fromCharCode(...bytes.subarray(0, 4)) === 'RIFF' &&
    String.fromCharCode(...bytes.subarray(8, 12)) === 'WEBP') return 'webp'
  return ''
}

export function upload(bytes: ArrayBuffer, index: number): UploadFile {
  if (bytes.byteLength > maxFileSize) throw new Error('单张图片不能超过 5 MB')
  const ext = format(new Uint8Array(bytes))
  if (!ext) throw new Error('请选择 PNG、JPEG 或 WebP 图片')
  return { bytes, type: 'image/' + ext, filename: 'photo-' + index + '.' + ext }
}
