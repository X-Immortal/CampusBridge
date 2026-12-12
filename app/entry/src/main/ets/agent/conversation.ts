import type { Services } from '../business/session'
import { HarmonyAgent, type AgentServices } from './HarmonyAgent'
import { Timeline, readAction, type Projection, type Thread } from './projection'
import type { StreamPort } from './stream'

export class Conversation {
  private readonly agent: HarmonyAgent
  private readonly timeline: Timeline
  private readonly subscription: { unsubscribe(): void }

  constructor(private id: string, network: StreamPort, services: AgentServices, view: Projection) {
    this.agent = new HarmonyAgent(id, network, services)
    this.timeline = new Timeline(view)
    this.subscription = this.timeline.subscribe(this.agent)
  }

  async restore(services: Services): Promise<void> {
    this.timeline.restore(await services.thread<Thread>(this.id), this.agent)
  }

  send(text: string): Promise<void> {
    return this.agent.submit({ text })
  }

  async action(json: string): Promise<void> {
    const userAction = readAction(json)
    const interrupt = this.agent.pendingInterrupts[0]
    if (interrupt?.reason === 'ask_user') {
      await this.agent.submit({ resume: { interruptId: interrupt.id, status: 'resolved', payload: userAction.context } })
    } else await this.agent.submit({ userAction })
  }

  cancel(): Promise<void> {
    return this.agent.abortRun()
  }

  dispose(): Promise<void> {
    this.subscription.unsubscribe()
    return this.cancel()
  }
}
