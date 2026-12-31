import { HarmonyAgent, type AgentServices, type Trigger } from './HarmonyAgent'
import { Timeline, type Projection, type Thread } from './projection'
import type { StreamPort } from './stream'
import type { Answer, CanvasContext, QuestionCard, QuestionAnswer, SteerInput } from './messages'

export function questionReply(card: QuestionCard, answer: Answer): QuestionAnswer {
  if (typeof answer === 'string' ? !answer.trim() : !Object.keys(answer).length) throw new Error('请填写答复')
  return { name: 'answer', questionId: card.questionId, answer }
}

export class Conversation {
  private readonly agent: HarmonyAgent
  private readonly timeline: Timeline
  private readonly subscription: { unsubscribe(): void }

  constructor(id: string, network: StreamPort, services: AgentServices, view: Projection) {
    this.agent = new HarmonyAgent(id, network, services)
    this.timeline = new Timeline(view)
    this.subscription = this.timeline.subscribe(this.agent)
  }

  restore(thread: Thread): void {
    this.timeline.restore(thread, this.agent)
  }

  submit(trigger: Trigger, context?: CanvasContext): Promise<void> {
    return this.agent.submit(trigger, context)
  }

  steered(id: string, input: SteerInput): void {
    this.timeline.accepted('message:' + id, input)
  }

  async answer(card: QuestionCard, answer: Answer, context?: CanvasContext): Promise<void> {
    const reply = questionReply(card, answer)
    if (card.mode === 'async') return this.submit({ userAction: reply }, context)
    const pending = this.agent.pendingInterrupts.find(item =>
      item.reason === 'ask_user' && item.metadata?.questionId === card.questionId)
    if (!pending) throw new Error('当前问题已变化')
    await this.submit({ resume: { interruptId: pending.id, status: 'resolved', payload: answer } })
  }

  async decide(interruptId: string, toolCallId: string, approve: boolean): Promise<void> {
    const pending = this.agent.pendingInterrupts.find(item => item.id === interruptId)
    const type = approve ? 'approve' : 'reject'
    const allowed = pending?.metadata?.allowedDecisions
    if (!toolCallId || pending?.reason !== 'tool_approval' || pending.metadata?.toolCallId !== toolCallId ||
      (allowed !== undefined && (!Array.isArray(allowed) || !allowed.includes(type)))) {
      throw new Error('待确认操作已变化，请重新核对')
    }
    await this.submit({ resume: { interruptId, status: 'resolved', payload: { type } } })
  }

  dispose(): Promise<void> {
    this.subscription.unsubscribe()
    return this.detach()
  }

  detach(): Promise<void> {
    return this.agent.detachActiveRun()
  }
}
