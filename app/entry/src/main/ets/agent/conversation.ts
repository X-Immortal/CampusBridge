import { HarmonyAgent, type AgentServices } from './HarmonyAgent'
import { Timeline, readAction, type Projection, type Thread } from './projection'
import type { StreamPort } from './stream'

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

  send(text: string): Promise<void> {
    return this.agent.submit({ text })
  }

  async action(json: string): Promise<void> {
    const userAction = readAction(json)
    if (userAction.name === 'navigateNative') throw new Error('请在本机打开详情')
    const interrupt = this.agent.pendingInterrupts[0]
    if (interrupt?.reason === 'ask_user') {
      if (userAction.surfaceId !== interrupt.metadata?.surfaceId) throw new Error('请先回答当前问题')
      await this.agent.submit({ resume: { interruptId: interrupt.id, status: 'resolved', payload: userAction.context } })
    } else await this.agent.submit({ userAction })
  }

  async dismissQuestion(interruptId: string): Promise<void> {
    const pending = this.agent.pendingInterrupts[0]
    if (pending?.reason !== 'ask_user' || pending.id !== interruptId) throw new Error('当前问题已变化')
    await this.agent.submit({ resume: { interruptId, status: 'cancelled', payload: null } })
  }

  async decide(interruptId: string, approvalId: string, approve: boolean): Promise<void> {
    const pending = this.agent.pendingInterrupts[0]
    if (!approvalId || !pending || pending.reason === 'ask_user' || pending.id !== interruptId ||
        pending.metadata?.approvalId !== approvalId || pending.metadata?.surfaceId !== 'panel_' + approvalId) {
      throw new Error('待确认操作已变化，请重新核对')
    }
    const payload = { approvalId, decisions: [{ type: approve ? 'approve' : 'reject' }] }
    await this.agent.submit({ resume: { interruptId, status: 'resolved', payload } })
  }

  cancel(): Promise<void> {
    return this.agent.abortRun()
  }

  dispose(): Promise<void> {
    this.subscription.unsubscribe()
    return this.cancel()
  }
}
