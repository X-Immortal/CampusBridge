import type { AgentSchema } from '@/api/agent'

function record(value: unknown): AgentSchema<'JsonObject'> {
  return value && typeof value === 'object' && !Array.isArray(value) ? value as AgentSchema<'JsonObject'> : {}
}

export function questionAnswers(payload: unknown, card?: AgentSchema<'QuestionCard'>) {
  const answers = record(payload)
  const fields = card?.questions ?? Object.keys(answers).map(id => ({ id, prompt: '' }))
  return fields.filter(q => Object.hasOwn(answers, q.id)).map(({ id, prompt }) => {
    const value = answers[id]
    return { id, prompt, text: Array.isArray(value) ? value.join('、') : value }
  })
}

export function formSurfaceId(payload: unknown) {
  const { surfaceId } = record(payload)
  if (typeof surfaceId === 'string') return surfaceId
}

function answerText(input: AgentSchema<'JsonObject'>, value: unknown) {
  if (input.variant === 'obscured') return '••••••'
  if (Array.isArray(input.options)) {
    const options = new Map(input.options.map(record).map(option => [option.value, option.label]))
    const values = Array.isArray(value) ? value : [value]
    return values.map(item => options.get(item)).filter(label => typeof label === 'string').join('、') || '未选择'
  }
  if (typeof value === 'boolean') return value ? '是' : '否'
  return typeof value === 'number' || typeof value === 'string' && value.trim() ? String(value) : '未填写'
}

// 以界面里的输入控件为准，按表单绑定取回提交时的值。
export function formResult(payload: unknown, surface?: AgentSchema<'SurfaceSnapshot'>) {
  const { sourceComponentId, context } = record(payload)
  const components = surface?.operations.flatMap(op => 'updateComponents' in op ? op.updateComponents.components.map(record) : []) ?? []
  const buttons = components.filter(item => item.component === 'Button')
  const source = buttons.find(item => item.id === sourceComponentId)
  const title = components.find(item => item.id === source?.child)?.text
  const bindings = record(record(record(source?.action).event).context)
  const inputs = new Map(components.filter(item => item.value).map(item => [record(item.value).path, item]))
  const answers = []
  for (const [key, value] of Object.entries(record(context))) {
    const path = record(bindings[key]).path
    const input = typeof path === 'string' ? inputs.get(path) : undefined
    if (!input) continue
    const label = typeof input.label === 'string' ? input.label : ''
    answers.push({ label, text: answerText(input, value) })
  }
  const action = typeof title === 'string' ? title.trim() : ''
  return { answers, action: answers.length && buttons.length === 1 ? '' : action || '已提交' }
}
