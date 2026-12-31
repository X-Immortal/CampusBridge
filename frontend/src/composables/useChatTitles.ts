import { reactive, watch, type Ref } from 'vue'
import { contentTitles } from '@/api/discovery'
import type { Schema } from '@/api/types'

type Context = Schema<'MessageContext'>
type Message = Pick<Schema<'MessageView'>, 'contextType' | 'contextId'>

export function useChatTitles(messages: Readonly<Ref<Message[]>>, draft: Ref<Context | undefined>) {
  const titles = reactive(new Map<string, string | null>())
  const pending = new Set<string>()
  const key = (type: Context['type'], id: number) => type + ':' + id

  watch([messages, draft], async ([items, context]) => {
    const missing: Context[] = []
    function include(type?: Message['contextType'], id?: Message['contextId']) {
      if (!type || !id || titles.has(key(type, id)) || pending.has(key(type, id))) return
      pending.add(key(type, id))
      missing.push({ type, id })
    }
    include(context?.type, context?.id)
    for (const item of items) include(item.contextType, item.contextId)
    for (let i = 0; i < missing.length; i += 100) {
      const batch = missing.slice(i, i + 100)
      try {
        const rows = await contentTitles({
          taskIds: batch.filter(r => r.type === 'TASK').map(r => r.id),
          postIds: batch.filter(r => r.type === 'POST').map(r => r.id)
        })
        for (const { type, id } of batch) titles.set(key(type, id), null)
        for (const { type, id, title } of rows) {
          if (type && id && title) titles.set(key(type, id), title)
        }
      } catch {
        // 保留原文链接，下次同步消息时重试。
      } finally {
        for (const { type, id } of batch) pending.delete(key(type, id))
      }
    }
  }, { immediate: true })

  return (type?: Message['contextType'], id?: Message['contextId']) => type && id ? titles.get(key(type, id)) : undefined
}
