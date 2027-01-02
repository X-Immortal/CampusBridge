import assert from 'node:assert/strict'
import { it } from 'node:test'
import { imagePath } from '../src/composables/agent/imageReference'

it('业务图片仅接受完整的资源路径，保留各级编号顺序', () => {
  assert.equal(imagePath('cb://user/42/avatar'), '/api/v1/users/42/avatar')
  assert.equal(imagePath('cb://post/2/image/9'), '/api/v1/posts/2/images/9')
  assert.equal(imagePath('cb://message/78/7/image/31'), '/api/v1/conversations/78/messages/7/images/31')
  assert.equal(imagePath('cb://dispute/4/image/91'), '/api/v1/disputes/4/images/91')
  assert.equal(imagePath('cb://proof/69/52/image/17'), '/api/v1/tasks/69/completion/52/images/17')
  for (const uri of ['cb://post/3', 'cb://post/2/image/0', 'cb://message/78/image', 'cb://user/1/avatar?x',
    'cb://proof/69/52/image/9007199254740992', 'https://example.org/', 'cb://post/3/image/1/../2']) {
    assert.equal(imagePath(uri), undefined)
  }
})
