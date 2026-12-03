import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import test from 'node:test'
import { validateImage } from '../src/services/imageFiles.js'

const source = await readFile(new URL('../src/views/HomeView.vue', import.meta.url), 'utf8')
const handler = source.match(/async function handleAvatarFileChange\(event\) \{[\s\S]*?\n\}/)[0]

function avatarContext() {
  const file = new File(['avatar'], 'avatar.png', { type: 'image/png' })
  const input = { files: [file], value: 'selected-avatar.png' }
  const context = {
    avatarUploading: { value: false },
    avatarRevision: { value: 0 },
    avatarLoadFailed: { value: true },
    profileForm: { avatarUrl: '/api/v1/users/1/avatar' },
    state: { profile: { avatarUrl: '/api/v1/users/1/avatar' } },
    validateImage,
    api: { uploadAvatar: async () => '/api/v1/users/1/avatar' },
    showToast: () => {}
  }
  const run = () => new Function(...Object.keys(context), 'event',
    handler + '\nreturn handleAvatarFileChange(event)')(...Object.values(context), { target: input })
  return { context, input, file, run }
}

test('successive avatar replacements refresh both displayed URLs while backend URL stays canonical', async () => {
  const { context, input, run } = avatarContext()
  await run()
  const first = context.profileForm.avatarUrl
  assert.equal(first, '/api/v1/users/1/avatar?v=1')
  assert.equal(context.state.profile.avatarUrl, first)
  assert.equal(context.avatarLoadFailed.value, false)
  assert.equal(input.value, '')
  input.value = 'selected-avatar.png'
  await run()
  assert.equal(context.profileForm.avatarUrl, '/api/v1/users/1/avatar?v=2')
  assert.notEqual(context.profileForm.avatarUrl, first)
  assert.equal(context.state.profile.avatarUrl, context.profileForm.avatarUrl)
  assert.equal(context.avatarUploading.value, false)
})

test('failed avatar save keeps the selected file and previous displayed avatar', async () => {
  const { context, input, file, run } = avatarContext()
  context.api.uploadAvatar = async () => { throw new Error('disk full') }
  await run()
  assert.equal(context.profileForm.avatarUrl, '/api/v1/users/1/avatar')
  assert.equal(context.state.profile.avatarUrl, '/api/v1/users/1/avatar')
  assert.equal(input.value, 'selected-avatar.png')
  assert.equal(input.files[0], file)
  assert.equal(context.avatarRevision.value, 0)
  assert.equal(context.avatarUploading.value, false)
})
