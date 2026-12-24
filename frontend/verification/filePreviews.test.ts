import assert from 'node:assert/strict'
import { imageError } from '@/constants/validation'
import { resolveObjectURL } from 'node:buffer'
import { it } from 'node:test'
import { effectScope, nextTick, shallowRef } from 'vue'
import { useFilePreviews } from '@/composables/useFilePreviews'

it('同名文件分别预览，排序复用地址，移除或离开时释放地址', async () => {
  const scope = effectScope()
  const a = new File(['a'], 'image.jpg')
  const b = new File(['b'], 'image.jpg')
  const files = shallowRef([a, b])
  const previews = scope.run(() => useFilePreviews(files))!
  const [first, second] = previews.value
  assert.notEqual(first, second)
  files.value = [b, a]
  await nextTick()
  assert.deepEqual(previews.value, [second, first])
  files.value = [a]
  await nextTick()
  assert.equal(resolveObjectURL(second), undefined)
  assert.equal(await resolveObjectURL(first)?.text(), 'a')
  scope.stop()
  assert.equal(resolveObjectURL(first), undefined)
})

it('图片允许 PNG、JPEG、WebP 和恰好 5 MB 的文件，拒绝超限或仅扩展名匹配的文件', () => {
  const limit = new Uint8Array(5 * 1024 * 1024)
  for (const type of ['image/png', 'image/jpeg', 'image/webp']) {
    assert.equal(imageError(new File([limit], 'photo', { type })), undefined)
  }
  assert.match(imageError(new File([limit, 'x'], 'photo.png', { type: 'image/png' }))!, /5 MB/)
  assert.match(imageError(new File(['x'], 'photo.png', { type: 'text/plain' }))!, /PNG/)
})
