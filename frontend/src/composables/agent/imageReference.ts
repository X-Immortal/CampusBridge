// 只将完整的业务图片引用映射到当前账号可访问的图片接口。
const images: [RegExp, string][] = [
  [/^cb:\/\/user\/([1-9]\d*)\/avatar$/, '/users/$1/avatar'],
  [/^cb:\/\/message\/([1-9]\d*)\/([1-9]\d*)\/image\/([1-9]\d*)$/, '/conversations/$1/messages/$2/images/$3'],
  [/^cb:\/\/post\/([1-9]\d*)\/image\/([1-9]\d*)$/, '/posts/$1/images/$2'],
  [/^cb:\/\/proof\/([1-9]\d*)\/([1-9]\d*)\/image\/([1-9]\d*)$/, '/tasks/$1/completion/$2/images/$3'],
  [/^cb:\/\/dispute\/([1-9]\d*)\/image\/([1-9]\d*)$/, '/disputes/$1/images/$2']
]

export function imagePath(uri: unknown) {
  if (typeof uri !== 'string') return
  for (const [pattern, path] of images) {
    const match = pattern.exec(uri)
    if (match && match.slice(1).every(id => Number.isSafeInteger(Number(id)))) {
      return '/api/v1' + uri.replace(pattern, path)
    }
  }
}
