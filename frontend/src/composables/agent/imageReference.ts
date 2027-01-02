import { isUuid } from '@/api/uuid'

// 只将完整的业务图片引用映射到当前账号可访问的图片接口。
const images: [RegExp, string][] = [
  [/^cb:\/\/user\/([\da-fA-F-]+)\/avatar$/, '/users/$1/avatar'],
  [/^cb:\/\/message\/([\da-fA-F-]+)\/([\da-fA-F-]+)\/image\/([\da-fA-F-]+)$/, '/conversations/$1/messages/$2/images/$3'],
  [/^cb:\/\/post\/([\da-fA-F-]+)\/image\/([\da-fA-F-]+)$/, '/posts/$1/images/$2'],
  [/^cb:\/\/proof\/([\da-fA-F-]+)\/([\da-fA-F-]+)\/image\/([\da-fA-F-]+)$/, '/tasks/$1/completion/$2/images/$3'],
  [/^cb:\/\/dispute\/([\da-fA-F-]+)\/image\/([\da-fA-F-]+)$/, '/disputes/$1/images/$2']
]

export function imagePath(uri: unknown) {
  if (typeof uri !== 'string') return
  for (const [pattern, path] of images) {
    const match = pattern.exec(uri)
    if (match && match.slice(1).every(isUuid)) {
      return '/api/v1' + uri.replace(pattern, path)
    }
  }
}
