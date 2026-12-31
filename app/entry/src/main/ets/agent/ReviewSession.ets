import { Campus, Page } from '../business/Campus'
import { Board } from '../tasks/records'
import { ServiceError } from '../business/session'
import { ThreadDetail, ThreadSource } from './assistantApi'
import { Proposal, proposal, reviewTarget, ReviewTarget, sameProposal } from './approval'
import { inspectApproval, Inspection } from './inspection'

export enum ReviewState { Checking, Ready, Stale, Failed, Sending, Uncertain }

@ObservedV2
export class ReviewSession {
  @Trace current?: Proposal
  @Trace checked?: Inspection
  @Trace state: ReviewState = ReviewState.Checking
  @Trace viewed?: ReviewTarget
  @Trace uncertain?: Proposal
  @Trace dismissed: boolean = false
  private generation: number = 0
  private owner: number
  private app: Campus
  private thread: () => string
  private send: (value: Proposal, approve: boolean) => void
  readonly refresh: () => void

  constructor(app: Campus, source: ThreadSource | undefined, thread: () => string, refresh: () => void,
    send: (value: Proposal, approve: boolean) => void) {
    this.app = app
    this.owner = app.userId
    this.thread = thread
    this.refresh = refresh
    this.send = send
    if (source?.proofId) this.viewed = { taskId: source.taskId, proofId: source.proofId }
  }

  pause(): void {
    this.generation++
    this.state = ReviewState.Checking
  }

  private active(key: number): boolean {
    return key === this.generation && !!this.owner && this.owner === this.app.userId
  }

  private async inspect(value: Proposal): Promise<Inspection> {
    try {
      return await inspectApproval(this.app.api, value.approval, this.owner)
    } catch (error) {
      if (error instanceof ServiceError && (error.status === 404 || error.status === 403)) {
        return { target: reviewTarget(value.approval), context: [], stale: error.message || '相关记录已不可见' }
      }
      throw error as Error
    }
  }

  async restore(detail: ThreadDetail, visible: boolean): Promise<void> {
    this.pause()
    const key = this.generation
    const value = proposal(detail)
    if (!this.current || !sameProposal(this.current, value)) this.checked = undefined
    this.current = value
    if (!visible || !value || !this.active(key)) return
    if (value.approval.approvalId === this.uncertain?.approval.approvalId) {
      this.state = ReviewState.Uncertain
      return
    }
    try {
      const result = await this.inspect(value)
      if (!this.active(key)) return
      this.checked = result
      this.state = result.stale ? ReviewState.Stale : ReviewState.Ready
    } catch (error) {
      if (this.active(key)) this.state = ReviewState.Failed
    }
  }

  needsProof(value: Proposal): boolean {
    const data = value.approval.summary
    return value.approval.actionName === 'handle_completion_proof' && Number(data.attachmentCount) > 0 &&
      (this.viewed?.taskId !== data.taskId || this.viewed?.proofId !== data.proofId)
  }

  async decide(value: Proposal, approve: boolean): Promise<void> {
    if (this.current !== value || !this.active(this.generation)) return
    if (approve ? this.state !== ReviewState.Ready || this.needsProof(value) :
      this.state !== ReviewState.Ready && this.state !== ReviewState.Stale && this.state !== ReviewState.Failed) return
    const key = ++this.generation
    this.state = ReviewState.Checking
    try {
      const latest = await this.app.api.assistant.thread(this.thread())
      if (!this.active(key)) return
      if (!sameProposal(value, proposal(latest))) {
        this.refresh()
        return
      }
      if (approve) {
        const fresh = await this.inspect(value)
        if (!this.active(key)) return
        if (fresh.stale || JSON.stringify(fresh) !== JSON.stringify(this.checked)) {
          this.checked = fresh
          this.state = fresh.stale ? ReviewState.Stale : ReviewState.Failed
          return
        }
      }
      this.state = ReviewState.Sending
      this.send(value, approve)
    } catch (error) {
      if (this.active(key)) this.state = ReviewState.Failed
    }
  }

  view(value: Proposal): void {
    const target = this.current === value && this.checked ? this.checked.target : reviewTarget(value.approval)
    if (target.taskId) {
      const proofId = this.state === ReviewState.Stale ? undefined : target.proofId
      this.app.open(Page.Task, { id: target.taskId, proofId, applicationId: target.applicationId,
        negotiationId: target.negotiationId, done: () => {
          if (this.current === value && proofId) this.viewed = target
        } })
    } else if (target.draftId && this.state !== ReviewState.Uncertain && this.uncertain !== value) {
      this.app.open(Page.TaskEdit, { id: target.draftId, text: 'draft' })
    } else if (target.postId) {
      this.app.open(Page.Post, { id: target.postId, replyId: target.replyId })
    } else if (value.approval.actionName === 'publish_community_post') {
      this.app.open(Page.Posts)
    } else if (value.approval.actionName === 'delete_task_draft') {
      this.app.open(Page.Drafts)
    } else {
      this.app.open(Page.Records, { index: target.applicationId ? Board.Applications : Board.Published })
    }
  }
}
