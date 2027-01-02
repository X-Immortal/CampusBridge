import { uuid } from './uuid'
import type * as api from '../../entry/src/main/ets/business/api'

export const completionProof: api.CompletionProofView = {
  deliveryDeadline: '', description: '', id: uuid(0), rejectReason: null, rejectedAt: null, submittedAt: '',
  submitterId: uuid(0), taskId: uuid(0)
}

export const contentItem: api.ContentItemView = {
  authorAvatarUrl: null, authorId: uuid(0), authorName: null, campus: null, createdAt: '', deadline: null,
  deliveryLocation: null, imageCount: 0, images: [], itemType: 'POST', likeCount: 0, location: null,
  markCount: 0, matchingMode: null, replyCount: 0, rewardAmount: null, rewardDescription: null,
  rewardType: null, sortTime: null, sourceId: uuid(0), status: 'PUBLISHED', summary: '', tags: [], title: '',
  viewerFollowsAuthor: false, viewerLiked: false, viewerMarked: false
}

export const file: api.FileView = {
  contentType: '', fileName: '', fileUrl: '', id: uuid(0), size: 0
}

export const message: api.MessageView = {
  content: '', contextId: null, contextType: null, conversationId: uuid(0), createdAt: '', fileId: null, id: uuid(0),
  imageUrl: null, sequence: 1, senderId: uuid(0), type: 'TEXT'
}

export const myReport: api.MyReport = {
  createdAt: '', description: null, handledAt: null, id: uuid(0), moderationDecisionId: null, reason: '',
  status: 'PENDING', targetId: uuid(0), targetSummary: null, targetType: 'POST'
}

export const negotiation: api.NegotiationView = {
  createdAt: '', expiresAt: '', expiryReason: null, handledAt: null, handlerId: null, id: uuid(0),
  initiatorId: uuid(0), reason: '', rejectionReason: null, status: 'PENDING'
}

export const notificationActor: api.NotificationActor = {
  avatarUrl: null, canFollow: false, following: false, followsYou: false, id: uuid(0), nickname: ''
}

export const notificationReply: api.NotificationReply = {
  canReply: false, content: '', id: uuid(0), parentContent: null, parentId: null, rootId: uuid(0),
  thumbnailUrl: null
}

export const notification: api.NotificationView = {
  actor: null, applicationId: null, content: '', createdAt: '', id: uuid(0), negotiationId: null,
  proofId: null, readAt: null, relatedId: null, relatedType: 'USER', reply: null, subjectTitle: null,
  targetUnavailable: false, title: '', type: 'ACCOUNT_DISABLED'
}

export const pointTransaction: api.PointTransactionView = {
  balanceAfter: 0, balanceDelta: 0, bizId: null, bizType: null, createdAt: '', frozenAfter: 0,
  frozenDelta: 0, id: uuid(0), paymentOrderId: null, remark: '', type: 'INITIAL_VERIFICATION'
}

export const post: api.PostView = {
  authorAvatarUrl: null, authorId: uuid(0), authorName: null, content: '', coverUrl: null, createdAt: '',
  id: uuid(0), imageCount: 0, likeCount: 0, markCount: 0, pinnedReplyId: null, replyCount: 0,
  status: 'PUBLISHED', tags: [], title: '', updatedAt: '', viewerLiked: null, viewerMarked: null
}

export const publicTaskSummary: api.PublicTaskSummary = {
  campus: '仙林', category: 'ERRAND', createdAt: '', deadline: '', deliveryDeadline: '',
  deliveryLocation: null, id: uuid(0), location: '', matchingMode: 'DIRECT_ACCEPT', rewardAmount: null,
  rewardDescription: null, rewardType: 'FREE', status: 'PENDING_REVIEW', summary: '', title: ''
}

export const reply: api.ReplyView = {
  authorAvatarUrl: null, authorId: uuid(0), authorName: null, childCount: 0, childPreview: [], content: '',
  createdAt: '', id: uuid(0), likeCount: 0, likedByCurrentUser: false, parentAuthorName: null,
  parentReplyId: null, postId: uuid(0), rootReplyId: null, status: 'PUBLISHED'
}

export const reportDecision: api.ReportDecisionView = {
  accountDisabled: false, action: 'DISMISSED', decisionNote: '', handledAt: '', id: uuid(0), severity: null,
  targetId: uuid(0), targetSummary: null, targetType: 'POST', targetUserId: null
}

export const taskReputation: api.TaskReputation = {
  completedCount: 0, positiveRate: 0, reviewCount: 0, userId: uuid(0), verified: false
}

export const taskDetail: api.TaskDetailView = {
  acceptedAt: null, campus: '仙林', cancellationReason: null, cancelledAt: null, candidateCount: null,
  category: 'ERRAND', completedAt: null, completionStandard: '', createdAt: '', deadline: '',
  deliveryDeadline: '', deliveryLocation: null, description: '', id: uuid(0), location: '',
  matchingMode: 'DIRECT_ACCEPT', myRole: null, providerId: null, providerName: null,
  providerReputation: null, rejectionReason: null, requesterId: uuid(0), requesterName: null,
  requesterReputation: taskReputation, requiresProof: false, rewardAmount: null, rewardDescription: null,
  rewardType: 'FREE', routeHint: null, status: 'PENDING_REVIEW', termsVersion: 0, title: '',
  updatedAt: ''
}

export const taskDispute: api.TaskDisputeView = {
  createdAt: '', handledAt: null, handlerId: null, id: uuid(0), initiatorId: null, initiatorRole: null,
  reason: null, ruling: null, rulingNote: null, status: 'OPEN', taskId: uuid(0), taskStatus: null
}

export const taskDraft: api.TaskDraftView = {
  campus: null, category: null, completionStandard: null, createdAt: '', deadline: null,
  deliveryDeadline: null, deliveryLocation: null, description: null, draftVersion: 0, id: uuid(0),
  location: null, matchingMode: null, requesterId: uuid(0), requiresProof: false, rewardAmount: null,
  rewardDescription: null, rewardType: null, routeHint: null, title: null, updatedAt: ''
}

export const taskHistory: api.TaskHistoryView = {
  createdAt: '', eventType: 'CREATED', fromStatus: null, id: uuid(0), negotiationId: null, newDeadline: null,
  note: null, operatorId: null, originalDeadline: null, taskId: uuid(0), toStatus: 'PENDING_REVIEW'
}

export const taskOverviewItem: api.TaskOverviewItem = {
  cancellationAt: null, candidateCount: 0, deadline: '', deliveryDeadline: '', dueAt: '',
  myRole: 'REQUESTER', negotiationId: null, nextAction: 'SELECT_PROVIDER', peerId: null, peerName: null,
  proofId: null, rewardAmount: null, rewardDescription: null, rewardType: 'FREE', submittedAt: null,
  taskId: uuid(0), taskStatus: 'PENDING_REVIEW', title: '', updatedAt: ''
}

export const userProfile: api.UserProfileView = {
  avatarUrl: null, bio: null, campus: null, college: null, interestTags: [], maskedStudentNumber: null,
  nickname: '', skillTags: [], userId: uuid(0), verified: false
}

export const userSearch: api.UserSearchView = {
  avatarUrl: null, bio: null, campus: null, college: null, followedByCurrentUser: false, nickname: '',
  userId: uuid(0), verified: false
}
