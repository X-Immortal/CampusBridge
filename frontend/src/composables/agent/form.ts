import type { AgentSchema } from '@/api/agent'

function record(value: unknown): AgentSchema<'JsonObject'> {
  return value && typeof value === 'object' && !Array.isArray(value) ? value as AgentSchema<'JsonObject'> : {}
}

export function questionAnswers(payload: unknown, card: AgentSchema<'QuestionCard'> | undefined, adjacent: boolean) {
  const answers = record(payload)
  const fields = card?.questions ?? Object.keys(answers).map(id => ({ id, prompt: '' }))
  const showPrompt = !adjacent || fields.length > 1
  return fields.filter(q => Object.hasOwn(answers, q.id)).map(({ id, prompt }) => {
    const value = answers[id]
    return { id, prompt: showPrompt ? prompt : '', text: Array.isArray(value) ? value.join('、') : value }
  })
}

// 只从原始快照读取字段和选项的文案。回显的值始终来自本次提交。
export function formResult(payload: unknown, surface?: AgentSchema<'SurfaceSnapshot'>) {
  const { sourceComponentId, context, name } = record(payload)
  if (!sourceComponentId) return { data: payload }
  const components = surface?.operations.flatMap(op => 'updateComponents' in op ? op.updateComponents.components.map(record) : []) ?? []
  const source = components.find(item => item.id === sourceComponentId)
  const fields = Object.entries(record(context))
  if (!fields.length) {
    const title = components.find(item => item.id === source?.child)?.text
    return { data: typeof title === 'string' ? title : name }
  }
  const bindings = record(record(record(source?.action).event).context)
  const labels: Record<string, string> = {}
  const data = Object.fromEntries(fields.map(([key, value]) => {
    const path = record(bindings[key]).path
    const input = typeof path === 'string' && components.find(item => record(item.value).path === path)
    if (!input) return [key, value]
    if (typeof input.label === 'string') labels[key] = input.label
    if (!Array.isArray(input.options)) return [key, value]
    const options = new Map(input.options.map(record).map(option => [option.value, option.label]))
    const label = (item: unknown) => options.get(item) ?? item
    return [key, Array.isArray(value) ? value.map(label) : label(value)]
  }))
  return { data, labels }
}
