import { toast } from '../ui/Common'
import { DisputeMaterial, materials, Operation } from './workflow'
import { ReviewView, TaskApplicationView, TaskCandidateView, TaskDetailView } from '../business/api'
import { Campus, issue } from '../business/Campus'
import { ServiceError } from '../business/session'

@ObservedV2
export class TaskModel {
  @Trace task: TaskDetailView | undefined = undefined
  @Trace application: TaskApplicationView | undefined = undefined
  @Trace reviews: ReviewView[] = []
  @Trace evidence: DisputeMaterial[] = []
  @Trace candidates: TaskCandidateView[] = []
  @Trace busy: boolean = false
  @Trace saving: boolean = false
  @Trace editing: boolean = false
  @Trace operation?: Operation
  @Trace error: string = ''
  @Trace actionError: string = ''
  @Trace relatedError: string = ''
  private request: number = 0
  private viewer: string = ''

  openOperation(operation?: Operation): void {
    this.operation = operation
    this.editing = true
  }

  async load(app: Campus, id: string): Promise<void> {
    const request = ++this.request
    this.busy = true
    this.error = ''
    this.relatedError = ''
    if (this.viewer !== app.userId || this.task?.id !== id) {
      this.viewer = app.userId
      this.task = undefined
      this.application = undefined
      this.candidates = []
      this.reviews = []
      this.evidence = []
    }
    try {
      const task = (await app.api.tasks.getTaskDetail(id)).data.data
      if (request !== this.request) return
      if (JSON.stringify(task) !== JSON.stringify(this.task)) this.task = task
      if (task?.status === 'COMPLETED' && task.myRole) {
        try {
          const reviews = (await app.api.reviews.listReviews(id)).data.data ?? []
          if (request === this.request) this.reviews = reviews
        } catch (error) {
          if (request === this.request) this.relatedError = issue(error as Error)
        }
      }
      if (task?.dispute?.id && task.myRole) {
        try {
          const detail = (await app.api.disputes.detail(task.dispute.id)).data.data
          if (request === this.request) this.evidence = detail ? materials(detail) : []
        } catch (error) {
          if (request === this.request) this.relatedError = issue(error as Error)
        }
      }
      if (!app.userId || task?.matchingMode !== 'APPLICATION' || task.status !== 'OPEN') {
        this.application = undefined
        this.candidates = []
        return
      }
      try {
        if (task.requesterId === app.userId) {
          const data = (await app.api.applications.listApplications(id)).data.data ?? []
          if (request === this.request) this.candidates = data.filter(v => v.status === 'PENDING')
        } else {
          const item = (await app.api.applications.pageMyApplications(undefined, id, undefined, 'NEWEST', 1, 1))
            .data.data?.items?.[0]
          if (request === this.request) {
            this.application = item?.task?.id === id && item.application?.applicantId === app.userId ?
              item.application : undefined
          }
        }
      } catch (error) {
        if (request === this.request) {
          this.application = undefined
          this.candidates = []
          this.relatedError = issue(error as Error)
        }
      }
    } catch (error) {
      if (request === this.request) {
        if (error instanceof ServiceError && [401, 403, 404].includes(error.status)) this.task = undefined
        this.error = issue(error as Error)
      }
    } finally {
      if (request === this.request) this.busy = false
    }
  }

  async perform(app: Campus, ui: UIContext, action: () => Promise<void>, success: string): Promise<boolean> {
    if (this.saving || this.busy || this.error || !this.task || !app.userId) return false
    const owner = app.userId
    this.saving = true
    this.actionError = ''
    try {
      await action()
      if (owner !== app.userId) return false
      app.taskChanged()
      toast(ui, success)
      return true
    } catch (error) {
      if (owner !== app.userId) return false
      if (error instanceof ServiceError && (error.status === 409 || error.status === 403)) {
        this.actionError = error.status === 409 ? '任务状态已更新，请重新核对任务约定' : error.message
        await this.load(app, this.task.id ?? '')
      } else {
        this.actionError = issue(error as Error)
      }
      toast(ui, this.actionError)
      return false
    } finally {
      this.saving = false
    }
  }
}
