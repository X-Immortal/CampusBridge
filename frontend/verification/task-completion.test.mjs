import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { URL } from 'node:url'

function canDisputeCompletion({ status, isOwner = false, isProvider = false }) {
  return Boolean((isOwner || isProvider) && ['IN_PROGRESS', 'PENDING_CONFIRMATION'].includes(status))
}

test('争议入口允许参与者在进行中或待确认时使用', () => {
  assert.equal(canDisputeCompletion({ status: 'IN_PROGRESS', isProvider: true }), true)
  assert.equal(canDisputeCompletion({ status: 'PENDING_CONFIRMATION', isOwner: true }), true)
  assert.equal(canDisputeCompletion({ status: 'ACCEPTED', isProvider: true }), false)
  assert.equal(canDisputeCompletion({ status: 'COMPLETED', isOwner: true }), false)
  assert.equal(canDisputeCompletion({ status: 'IN_PROGRESS' }), false)
})

test('详情弹窗包含凭证上传、提交、确认、驳回和争议交互', async () => {
  const source = await readFile(new URL('../src/views/TaskListView.vue', import.meta.url), 'utf8')

  assert.match(source, /class="completion-panel"/)
  assert.match(source, /@click="startDetailTask"/)
  assert.match(source, /@change="handleCompletionFiles"/)
  assert.doesNotMatch(source, /uploadAttachment|attachmentIds/)
  assert.match(source, /@submit\.prevent="submitCompletionProof"/)
  assert.match(source, /api\.submitTaskCompletion\(detailTask\.value\.id,\s*\{[\s\S]*?description:[\s\S]*?completionAttachments\.value\.map/)
  assert.match(source, /submitQuickConfirmCompletion/)
  assert.match(source, /openCompletionResolution\('REJECT_COMPLETION'\)/)
  assert.match(source, /openCompletionResolution\('DISPUTE'\)/)
  assert.match(source, /api\.confirmTaskCompletion\(detailTask\.value\.id\)/)
  assert.match(source, /api\.rejectTaskCompletion\(detailTask\.value\.id,\s*\{ reason \}\)/)
  assert.match(source, /api\.disputeTaskCompletion\(detailTask\.value\.id,\s*\{ reason \}\)/)
})

test('发布者和接单者的任务详情会展示已提交的文字与附件', async () => {
  const source = await readFile(new URL('../src/views/TaskListView.vue', import.meta.url), 'utf8')

  assert.match(source, /const completionProof = computed\(\(\) => taskDetail\.value\?\.completionProof/)
  assert.match(source, /taskDetail\.value\?\.attachments/)
  assert.match(source, /v-if="completionProof"/)
  assert.match(source, /\{\{ proofDescription \|\|/)
  assert.match(source, /v-for="attachment in proofAttachmentItems"/)
})
