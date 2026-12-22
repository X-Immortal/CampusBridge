import type { Schema } from '@/api/types'

export const messageTypes = {
  TEXT: '文字', IMAGE: '图片'
} satisfies Record<NonNullable<Schema<'MessageView'>['type']>, string>
