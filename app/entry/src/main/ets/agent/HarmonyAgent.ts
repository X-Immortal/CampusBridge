import { AbstractAgent, type RunAgentParameters } from '@ag-ui/client'
import type { BaseEvent, RunAgentInput, ResumeEntry, UserMessage } from '@ag-ui/core'
import type { Observable } from 'rxjs'
import { ServiceError } from '../business/session'
import { compose, type CanvasContext, type Submission } from './messages'
import { stream, type Session, type StreamPort } from './stream'

export type { UserAction } from './messages'
export type Trigger = Submission | { resume: ResumeEntry }
export interface AgentServices {
  tokens: Session
}

export class HarmonyAgent extends AbstractAgent {
  private active = false
  private latest?: UserMessage

  constructor(threadId: string, private port: StreamPort, private services: AgentServices) {
    super({ threadId, agentId: 'campusbridge' })
  }

  async submit(trigger: Trigger, context?: CanvasContext): Promise<void> {
    if (this.active) throw new Error('当前会话正在生成')
    if (['text', 'userAction', 'continue', 'resume'].filter(key => key in trigger).length !== 1) {
      throw new Error('每次请求须且只能提供一种输入')
    }
    const params: RunAgentParameters = { runId: this.port.id() }
    const pending = this.pendingInterrupts
    if ('resume' in trigger) {
      const selected = pending.find(item => item.id === trigger.resume.interruptId)
      if (!selected) throw new Error('待答事项已变化')
      // SDK 要求一次答复全部中断，服务端按单个编号恢复并在终态返回剩余项。
      this.pendingInterrupts = [selected]
      params.resume = [trigger.resume]
    } else {
      if (pending.length) throw new ServiceError(409, 'INTERRUPT_PENDING', '请先处理待答事项')
      const body = compose(trigger, () => this.port.id(), context)
      this.latest = body.messages[0]
      params.forwardedProps = body.forwardedProps
    }
    this.active = true
    try {
      await this.runAgent(params)
    } catch (error) {
      this.pendingInterrupts = pending
      throw error
    } finally {
      this.latest = undefined
      this.active = false
    }
  }

  protected override prepareRunAgentInput(params?: RunAgentParameters): RunAgentInput {
    const input = super.prepareRunAgentInput(params)
    input.messages = this.latest ? [this.latest] : []
    if (params?.resume) delete input.forwardedProps
    return input
  }

  override run(input: RunAgentInput): Observable<BaseEvent> {
    return stream(input, this.port, this.services.tokens)
  }
}
