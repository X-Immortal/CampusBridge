import type { AgentSubscriber } from '@ag-ui/client'
import type { UserMessage, ResumeEntry } from '@ag-ui/core'
import { useSessionStore } from '@/stores/session'
import { agentPrefix, threadPath, windowHeaders, type AgentSchema } from './agent'
import { ApiError } from './http'

export type RunInput =
  | { messages: UserMessage[]; forwardedProps: AgentSchema<'ForwardedProps'>; resume?: never }
  | { messages: []; resume: ResumeEntry[]; forwardedProps?: never }

export async function streamRun(threadId: string, input: RunInput, subscriber: AgentSubscriber, signal: AbortSignal) {
  const session = useSessionStore()
  const version = session.sessionVersion
  let token = session.accessToken
  let failure: ApiError | undefined
  // A fresh SDK instance isolates the new input from history and from other pending interrupts.
  const { HttpAgent } = await import('@ag-ui/client')
  const agent = new HttpAgent({
    threadId, url: agentPrefix + threadPath(threadId) + '/runs/stream',
    initialMessages: input.messages, headers: windowHeaders,
    async fetch(url, init) {
      const headers = new Headers(init.headers)
      if (input.resume) {
        // HttpAgent supplies an empty object by default, even on resume.
        const body = JSON.parse(String(init.body))
        delete body.forwardedProps
        init.body = JSON.stringify(body)
      }
      function send() {
        signal.throwIfAborted()
        if (!session.isCurrent(version) || !token) throw new Error('登录会话已变化')
        headers.set('Authorization', 'Bearer ' + token)
        return fetch(url, { ...init, headers, signal })
      }
      let response = await send()
      if (response.status === 401 && session.isCurrent(version)) {
        await response.body?.cancel()
        token = await session.renewSession(version, token)
        response = await send()
        if (response.status === 401 && session.isCurrent(version)) session.expire()
      }
      if (!response.ok) {
        const data: AgentSchema<'ErrorResponse'> | undefined = await response.json().catch(() => undefined)
        failure = new ApiError(data?.errors?.map(field => field.message).join('；') || data?.message || '无法启动助手，请稍后重试',
          response.status, data?.code === 'SERVICE_UNAVAILABLE' ? data.code : undefined)
        throw failure
      }
      return response
    }
  })
  const runId = Array.from(crypto.getRandomValues(new Uint32Array(4))).join('-')
  return agent.runAgent({ runId, forwardedProps: input.forwardedProps, resume: input.resume }, subscriber)
    .catch(error => { throw failure ?? error })
}
