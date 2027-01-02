import { uuid } from './uuid'
import assert from 'node:assert/strict'
import { it } from 'node:test'
import { imagePath } from '../src/composables/agent/imageReference'

it('业务图片仅接受完整的资源路径，保留各级编号顺序', () => {
  assert.equal(imagePath(`cb://user/${uuid(42)}/avatar`), `/api/v1/users/${uuid(42)}/avatar`)
  assert.equal(imagePath(`cb://post/${uuid(2)}/image/${uuid(9)}`), `/api/v1/posts/${uuid(2)}/images/${uuid(9)}`)
  assert.equal(imagePath(`cb://message/${uuid(78)}/${uuid(7)}/image/${uuid(31)}`), `/api/v1/conversations/${uuid(78)}/messages/${uuid(7)}/images/${uuid(31)}`)
  assert.equal(imagePath(`cb://dispute/${uuid(4)}/image/${uuid(91)}`), `/api/v1/disputes/${uuid(4)}/images/${uuid(91)}`)
  assert.equal(imagePath(`cb://proof/${uuid(69)}/${uuid(52)}/image/${uuid(17)}`), `/api/v1/tasks/${uuid(69)}/completion/${uuid(52)}/images/${uuid(17)}`)
  for (const uri of [`cb://post/${uuid(3)}`, 'cb://post/2/image/0', `cb://message/${uuid(78)}/image`, `cb://user/${uuid(1)}/avatar?x`,
    'cb://proof/69/52/image/9007199254740992', 'https://example.org/', `cb://post/${uuid(3)}/image/${uuid(1)}/../${uuid(2)}`]) {
    assert.equal(imagePath(uri), undefined)
  }
})
