import type { UserMessage } from '@ag-ui/core'

export type Reference =
  | { type: 'task', taskId: number, termsVersion?: number }
  | { type: 'draft', draftId: number, draftVersion?: number }
  | { type: 'proof', taskId: number, proofId: number }
  | { type: 'application', taskId: number, applicationId: number }
  | { type: 'negotiation', taskId: number, negotiationId: number }
  | { type: 'post', postId: number }
  | { type: 'reply', postId: number, replyId: number }
  | { type: 'user', userId: number }
  | { type: 'notification', notificationId: number }

export interface Picture {
  type: 'image'
  source: { type: 'data', mimeType: string, value: string }
}

export type Block = Picture | { type: 'text', text: string }
export type Content = string | Block[]

export interface MessageInput {
  text: string
  pictures?: Picture[]
  references?: Reference[]
}

export interface UserAction {
  name: string
  surfaceId: string
  sourceComponentId: string
  context: Record<string, unknown>
}

export type Answer = string | Record<string, string | string[]>
export interface Question {
  id: string
  prompt: string
  options?: string[]
  multiple?: boolean
  allowFreeText?: boolean
}

export interface QuestionCard {
  questionId: string
  mode: 'sync' | 'async'
  questions: Question[]
  createdAt: string
}

export interface QuestionAnswer {
  name: 'answer'
  questionId: string
  answer: Answer
}

export interface CanvasContext {
  a2uiClientDataModel?: { version: 'v0.9.1', surfaces: Record<string, object> }
  canvasRevisions?: Record<string, number>
}

export interface ForwardedProps extends CanvasContext {
  userAction?: UserAction | QuestionAnswer
  references?: Reference[]
  continue?: boolean
}

export interface SteerInput {
  messages: UserMessage[]
  forwardedProps?: ForwardedProps
}

export type Submission = MessageInput | { userAction: UserAction | QuestionAnswer } | { continue: true }

export function compose(input: Submission, id: () => string, context: CanvasContext = {}): SteerInput {
  const props: ForwardedProps = { ...context }
  const messages: UserMessage[] = []
  if ('text' in input) {
    const text = input.text.trim()
    if (Array.from(text).length > 8000) throw new Error('文字不能超过 8000 字')
    const pictures = input.pictures ?? []
    if (!text && !pictures.length) throw new Error('消息不能为空')
    const content: Content = pictures.length ?
      (text ? [{ type: 'text', text }, ...pictures] : pictures) : text
    messages.push({ role: 'user', id: id(), content })
    if (input.references?.length) props.references = input.references
  } else if ('userAction' in input) props.userAction = input.userAction
  else props.continue = true
  return { messages, forwardedProps: Object.keys(props).length ? props : undefined }
}
