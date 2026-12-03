import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'

const source = await readFile(new URL('../src/views/TaskPublishView.vue', import.meta.url), 'utf8')
const save = source.match(/async function handleSaveDraft\(\) \{[\s\S]*?\n\}/)[0]
const payloadBuilder = source.match(/function buildDraftPayload\(\) \{[\s\S]*?\n\}/)[0]

function createContext({ verified = true, fail = false } = {}) {
  const calls = []
  const messages = []
  const form = { title: 'Incomplete draft', location: '', rewardAmount: 5 }
  let localSaves = 0
  const context = {
    submitting: { value: false }, loadingSource: { value: false },
    sourceTaskId: { value: '' }, sourceTask: { value: null }, lastCreatedTask: { value: null },
    canPublish: { value: verified },
    hasDraftContent: () => true,
    buildDraftPayload: () => ({ ...form }),
    persistLocalDraft: () => { localSaves++ },
    normalizeTaskResult: value => value,
    showToast: (text, options) => messages.push({ text, ...options }),
    api: {
      saveTaskDraft: async body => {
        calls.push(['create', body])
        if (fail) throw new Error('Network unavailable')
        return { id: 31, status: 'DRAFT', ...body }
      },
      updateTaskDraft: async (id, body) => {
        calls.push(['update', id, body])
        if (fail) throw new Error('Network unavailable')
        return { id: 31, status: 'DRAFT', ...body }
      }
    },
    router: {
      replace: async route => {
        assert.equal(route.name, 'task-publish')
        context.sourceTaskId.value = route.query.draftId
      }
    }
  }
  context.isEditingDraft = { get value() { return context.sourceTask.value?.status === 'DRAFT' } }
  return {
    context, calls, messages, form,
    get localSaves() { return localSaves },
    run: () => new Function(...Object.keys(context), save + '\nreturn handleSaveDraft()')(...Object.values(context))
  }
}

test('incomplete draft creates once and subsequent saves update the same server ID', async () => {
  const state = createContext()
  await state.run()
  state.form.location = 'North gate'
  await state.run()
  assert.equal(state.calls.length, 2)
  assert.equal(state.calls[0][0], 'create')
  assert.equal(state.calls[0][1].location, '')
  assert.deepEqual(state.calls[1], ['update', '31', { ...state.form }])
  assert.equal(state.context.submitting.value, false)
})

test('failed server save retains local input and reports failure instead of success', async () => {
  const state = createContext({ fail: true })
  await state.run()
  assert.equal(state.localSaves, 1)
  assert.equal(state.form.title, 'Incomplete draft')
  assert.equal(state.context.sourceTaskId.value, '')
  assert.equal(state.context.submitting.value, false)
  assert.equal(state.messages.at(-1).type, 'warning')
})

test('unverified user keeps a local draft without issuing a server write', async () => {
  const state = createContext({ verified: false })
  await state.run()
  assert.equal(state.localSaves, 1)
  assert.equal(state.calls.length, 0)
})

test('saving a draft waits for the source task and prevents duplicate pending writes', async () => {
  const state = createContext()
  state.context.submitting.value = true
  await state.run()
  state.context.submitting.value = false
  state.context.sourceTaskId.value = '31'
  await state.run()
  assert.equal(state.calls.length, 0)
  assert.equal(state.messages.at(-1).type, 'warning')
})

test('production draft payload preserves reward amount and permits missing publication fields', () => {
  const taskForm = {
    category: '', title: ' Draft ', description: '', campus: '', location: '', deliveryLocation: '',
    deadline: '', rewardType: 'POINTS', rewardDescription: '', rewardAmount: 5, completionStandard: '',
    requiresProof: false, onlyInAppContact: true, allowOfflineContact: false, isInstantTask: false,
    routeHint: '', riskDisclosureConfirmed: false, sensitiveReason: ''
  }
  const helpers = ['optionalText', 'optionalNumber', 'normalizeDeadline'].map(name =>
    source.match(new RegExp('function ' + name + '\\([^]*?\\n\\}'))[0]).join('\n')
  const result = new Function('taskForm', helpers + '\n' + payloadBuilder + '\nreturn buildDraftPayload()')(taskForm)
  assert.equal(result.title, 'Draft')
  assert.equal(result.rewardAmount, 5)
  assert.equal(result.category, undefined)
  assert.equal(result.location, undefined)
})
