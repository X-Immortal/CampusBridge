import { uuid } from './uuid'
import type { Schema } from '@/api/types'

export function taskDetail(fields: Partial<Schema<'TaskDetailView'>> = {}): Schema<'TaskDetailView'> {
  const requesterId = fields.requesterId ?? uuid(2)
  return {
    id: uuid(1), title: '帮忙取件', requesterId, requesterName: '小陈', providerId: null, providerName: null,
    requesterReputation: { userId: requesterId, verified: true, completedCount: 0, positiveRate: 0, reviewCount: 0 },
    providerReputation: null, myRole: null, termsVersion: 1, status: 'OPEN', candidateCount: 0,
    category: 'ERRAND', matchingMode: 'DIRECT_ACCEPT', campus: '仙林', location: '驿站', deliveryLocation: null,
    description: '一个包裹', completionStandard: '送到门口', requiresProof: false, routeHint: null,
    rewardType: 'FREE', rewardAmount: null, rewardDescription: null, rejectionReason: null,
    deadline: '2099-03-04T12:00:00', deliveryDeadline: '2099-03-05T12:00:00',
    createdAt: '2099-03-01T12:00:00', updatedAt: '2099-03-01T12:00:00',
    acceptedAt: null, completedAt: null, cancelledAt: null, cancellationReason: null,
    ...fields
  }
}

export function reply(index: number, fields: Partial<Schema<'ReplyView'>> = {}): Schema<'ReplyView'> {
  return {
    id: uuid(index), postId: uuid(1), authorId: uuid(2), authorName: '小陈', authorAvatarUrl: null,
    content: '图书馆三楼', createdAt: '2026-12-13T12:00:00', status: 'PUBLISHED',
    rootReplyId: null, parentReplyId: null, parentAuthorName: null, childCount: 0, childPreview: [],
    likedByCurrentUser: false, likeCount: 0, ...fields
  }
}
