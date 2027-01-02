import { reactive, watch, type Ref } from 'vue'
import { contentTitles } from '@/api/discovery'
import type { Schema } from '@/api/types'
import { referenceKey } from './references'

type Context = Schema<'MessageContext'>
type Message = Pick<Schema<'MessageView'>, 'content'>
export type ChatReference = Exclude<Schema<'MessagePart'>, { type: 'text' }>

export function sourceReference(context: Context): ChatReference {
  return context.type === 'TASK' ? { type: 'task', taskId: context.id } : { type: 'post', postId: context.id }
}

export function useChatTitles(messages: Readonly<Ref<Message[]>>, draft: Ref<Context | undefined>) {
  const titles = reactive(new Map<string, string | null>())
  const pending = new Set<string>()

  watch([messages, draft], async ([items, context]) => {
    const missing: ChatReference[] = []
    function include(item: ChatReference) {
      const key = referenceKey(item)
      if (titles.has(key) || pending.has(key)) return
      pending.add(key)
      missing.push(item)
    }
    if (context) include(sourceReference(context))
    for (const message of items) {
      for (const part of message.content) if (part.type !== 'text') include(part)
    }
    for (let i = 0; i < missing.length; i += 100) {
      const batch = missing.slice(i, i + 100)
      try {
        const rows = await contentTitles({
          taskIds: batch.flatMap(r => r.type === 'task' ? [r.taskId] : []),
          postIds: batch.flatMap(r => r.type === 'post' ? [r.postId] : []),
          userIds: batch.flatMap(r => r.type === 'user' ? [r.userId] : []),
          replyIds: batch.flatMap(r => r.type === 'reply' ? [r.replyId] : [])
        })
        for (const ref of batch) titles.set(referenceKey(ref), null)
        for (const { type, id, title, postId } of rows) {
          const key = type === 'REPLY' ? 'reply/' + postId + '/' + id : type.toLowerCase() + '/' + id
          titles.set(key, title)
        }
      } catch {
        // 保留原文链接，下次同步消息时重试。
      } finally {
        for (const ref of batch) pending.delete(referenceKey(ref))
      }
    }
  }, { immediate: true })

  return (item: ChatReference) => titles.get(referenceKey(item))
}
