import { NotificationView } from '../business/api'
import { Campus, Page } from '../business/Campus'

export async function openNotification(app: Campus, notice: NotificationView, compose: boolean,
  valid: () => boolean): Promise<void> {
  const id = notice.relatedId
  if (!id || !valid()) return
  switch (notice.relatedType) {
    case 'POST':
      app.open(Page.Post, { id, replyId: notice.reply?.id, compose,
        text: notice.type === 'CONTENT_REVIEWED' ? '' : 'discussion' })
      break
    case 'USER': app.open(Page.Profile, { id }); break
    case 'VERIFICATION': app.open(Page.Verification); break
    case 'REPORT': app.open(Page.Decision, { id }); break
    case 'TASK':
      app.open(Page.Task, { id, proofId: notice.proofId ?? undefined, negotiationId: notice.negotiationId ?? undefined,
        applicationId: notice.type === 'APPLICATION_CREATED' ? notice.applicationId ?? undefined : undefined,
        focus: notice.type === 'REVIEW_RECEIVED' ? 'reviews' : undefined })
      break
    case 'DISPUTE':
      const task = (await app.api.disputes.detail(id)).data.data?.dispute?.taskId
      if (task && valid()) {
        app.open(Page.Task, { id: task, focus: 'dispute' })
      }
      break
  }
}
