import assert from 'node:assert/strict'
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
