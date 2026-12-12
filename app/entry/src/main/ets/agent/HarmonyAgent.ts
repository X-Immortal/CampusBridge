import { AbstractAgent, type RunAgentParameters } from '@ag-ui/client'
import type { BaseEvent, RunAgentInput, ResumeEntry, UserMessage } from '@ag-ui/core'
import { EMPTY, type Observable } from 'rxjs'
import { ServiceError } from '../business/session'
import { stream, type Session, type StreamPort } from './stream'

export interface UserAction {
  name: string
  surfaceId: string
  sourceComponentId: string
  context: Record<string, unknown>
}

export type Trigger = { text: string } | { userAction: UserAction } | { resume: ResumeEntry }

export interface AgentServices {
  tokens: Session
  cancel(threadId: string, runId: string): Promise<void>
}

export class HarmonyAgent extends AbstractAgent {
  private active?: string
  private latest?: UserMessage
  private stopping = false

  constructor(threadId: string, private port: StreamPort, private services: AgentServices) {
    super({ threadId, agentId: 'campusbridge' })
  }

  async submit(trigger: Trigger): Promise<void> {
    if (this.active) throw new Error('当前会话正在生成')
    const inputs = ['text', 'userAction', 'resume'].filter(key => key in trigger)
    if (inputs.length !== 1) throw new Error('每次请求须且只能提供一种输入')
    if ('text' in trigger && !trigger.text.trim()) throw new Error('消息不能为空')
    const pending = this.pendingInterrupts[0]
    if (pending && !('resume' in trigger)) {
      if (pending.reason !== 'ask_user' || !('text' in trigger)) {
        throw new ServiceError(409, 'INTERRUPT_PENDING', '请先处理当前中断')
      }
      // AbstractAgent 要求答复挂起中断，使用服务端等价的 ask_user 恢复形式。
      trigger = { resume: { interruptId: pending.id, status: 'resolved', payload: trigger.text } }
    }
    const params: RunAgentParameters = { runId: this.port.id() }
    if ('text' in trigger) {
      this.latest = { role: 'user', id: this.port.id(), content: trigger.text }
      this.addMessage(this.latest)
    } else if ('userAction' in trigger) {
      params.forwardedProps = { userAction: trigger.userAction }
    } else params.resume = [trigger.resume]
    this.active = params.runId
    try {
      await this.runAgent(params)
    } finally {
      this.latest = undefined
      this.active = undefined
      this.stopping = false
    }
  }

  protected override prepareRunAgentInput(params?: RunAgentParameters): RunAgentInput {
    const input = super.prepareRunAgentInput(params)
    input.messages = this.latest ? [this.latest] : []
    return input
  }

  override run(input: RunAgentInput): Observable<BaseEvent> {
    if (this.stopping) return EMPTY
    const triggers = Number(input.messages[0]?.role === 'user') +
      Number(input.forwardedProps?.userAction != null) + Number(Boolean(input.resume?.length))
    if (triggers !== 1 || input.messages.length > 1 || (input.resume?.length ?? 0) > 1) {
      throw new Error('无效的 AG-UI 请求输入')
    }
    return stream(input, this.port, this.services.tokens)
  }

  override async abortRun(): Promise<void> {
    const id = this.active
    if (!id || this.stopping) return
    this.stopping = true
    await Promise.all([this.detachActiveRun(), this.services.cancel(this.threadId, id)])
  }
}
