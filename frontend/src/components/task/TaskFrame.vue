<script setup lang="ts">
import { ArrowRight, CheckCircle2, Clock3, MapPin, Scale } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { rewardTypes, taskCategories } from '@/constants/task'
import TaskReward from './TaskReward.vue'
import TaskParticipant from './TaskParticipant.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'

defineProps<{
  task?: Schema<'TaskListItemView'>
  status?: string
  tone?: 'waiting' | 'done' | 'dispute'
  rewardNote?: string
  peer?: { id?: number; name?: string; role: 'REQUESTER' | 'PROVIDER'; reputation?: Schema<'PublicReputation'> }
}>()
</script>

<template>
  <div class="task-frame">
    <header class="task-heading">
      <div class="title-line">
        <h1>{{ task?.title || '任务详情' }}</h1>
        <span v-if="status" class="task-status" :class="tone">
          <Scale v-if="tone === 'dispute'" :size="15" />
          <CheckCircle2 v-else-if="tone === 'done'" :size="15" />
          <Clock3 v-else :size="15" />
          {{ status }}
        </span>
      </div>
      <div v-if="task?.campus || task?.location || task?.deliveryLocation" class="places">
        <MapPin :size="15" />
        {{ [task.campus, task.location].filter(Boolean).join(' · ') }}
        <template v-if="task.deliveryLocation"><ArrowRight :size="14" /> {{ task.deliveryLocation }}</template>
      </div>
      <div class="facts">
        <span v-if="task?.category">{{ taskCategories[task.category] }}</span>
        <slot name="facts" />
        <span v-if="task?.rewardType">
          <template v-if="task.rewardType === 'ONLINE' && task.rewardAmount != null">¥{{ task.rewardAmount }} · </template>
          {{ rewardTypes[task.rewardType] }}
        </span>
      </div>
    </header>
    <aside class="task-rail" aria-label="任务资料与相关操作">
      <section v-if="peer?.id" class="peer">
        <TaskParticipant :user-id="peer.id" :name="peer.name" :role="peer.role" :reputation="peer.reputation" />
        <ChatStartButton :peer-id="peer.id" :context="task?.id ? { type: 'TASK', id: task.id } : undefined" />
      </section>
      <div class="extra">
        <section v-if="task?.rewardType" class="payment">
          <span>任务报酬</span>
          <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" large />
          <span v-if="rewardNote">{{ rewardNote }}</span>
          <span v-if="task.rewardDescription" class="preserve-lines">{{ task.rewardDescription }}</span>
        </section>
        <slot name="rail" />
      </div>
    </aside>
    <article class="task-body"><slot /></article>
  </div>
</template>

<style scoped>
.task-frame {
  --inset: clamp(18px, 2.1vw, 28px);
  display: grid;
  grid-template-columns: minmax(0, 1fr) 290px;
  grid-template-rows: auto 1fr;
  grid-template-areas: 'head rail' 'body rail';
  align-items: start;
  column-gap: 18px;
  overflow-wrap: anywhere;
}
.task-heading, .task-rail, .task-body { background: var(--color-surface); min-width: 0; }
.task-heading { grid-area: head; padding: var(--inset) var(--inset) 0; border-radius: 14px 14px 0 0; }
.task-body { grid-area: body; border-radius: 0 0 14px 14px; padding: 20px var(--inset) var(--inset); display: grid; gap: 20px; grid-template-columns: minmax(0, 1fr); }
.title-line, .places, .facts { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.title-line { justify-content: space-between; margin-bottom: 12px; }
h1 { flex: 1 1 12em; font-size: 1.36rem; margin: 0; line-height: 1.4; }
.task-status { display: inline-flex; align-items: center; gap: 5px; border-radius: 6px; padding: 4px 9px; font-size: var(--font-size-sm); font-weight: 600; color: var(--color-brand); background: var(--color-brand-soft); }
.waiting, .dispute { color: var(--color-warning-text); background: var(--color-warning-bg); }
.done { color: var(--color-success-text); background: var(--color-success-bg); }
.places { font-size: .93rem; margin-bottom: 6px; }
.facts { gap: 6px 16px; border-bottom: 1px solid var(--color-border-soft); padding-bottom: 18px; }
.facts, .places svg, .payment { color: var(--color-text-secondary); font-size: var(--font-size-sm); }
.task-rail { grid-area: rail; padding: 0 21px; border-radius: 14px; }
.peer, .extra, .payment { display: grid; gap: 12px; }
.peer, .payment, .extra :slotted(section) { padding-block: 20px; }
.peer, .payment { border-bottom: 1px solid var(--color-border-soft); }
.payment { gap: 7px; }
.extra { gap: 0; }
.extra :deep(.el-button + .el-button) { margin-left: 0; }
.extra :slotted(section) { display: grid; gap: 12px; text-align: center; font-size: var(--font-size-sm); }
.task-body :slotted(section.task-subsection) { border: 0; padding: 0; border-radius: 0; }
.task-body :deep(h2) { margin: 0; font-size: 1.02rem; }
.task-body :deep(p) { margin: 6px 0 0; line-height: 1.75; }
.task-body :deep(.el-steps--simple) { padding: 14px 6%; background: var(--color-surface-subtle); }
.task-body :deep(.el-step.is-simple .el-step__title) { font-size: var(--font-size-sm); max-width: none; }
.task-body :deep(.el-step.is-simple .el-step__title.is-success) { color: var(--color-success-text); }
.task-body :deep(.el-step__head.is-process) { color: var(--color-brand); border-color: var(--color-brand); }
@media (max-width: 890px) {
  .task-frame { grid-template-columns: minmax(0, 1fr) 246px; column-gap: 12px; }
  .task-rail { padding-inline: 15px; }
}
@media (max-width: 760px) {
  .task-frame { grid-template-columns: minmax(0,1fr); grid-template-areas: 'head' 'peer' 'body' 'extra'; grid-template-rows: auto; }
  .task-rail { display: contents; }
  .peer, .extra { padding: 14px var(--inset); background: var(--color-surface); }
  .peer :deep(.participant-card__stats) { gap: 3px 8px; }
  .peer :deep(.el-button) { padding-inline: 9px; }
  .peer { grid-area: peer; grid-template-columns: minmax(0, 1fr) auto; align-items: center; }
  .extra { grid-area: extra; border-radius: 14px; margin-top: 10px; padding-block: 0; }
  h1 { font-size: 1.17rem; }
  .task-body :deep(.el-steps--simple) { padding: 12px 6px; }
  .task-body :deep(.el-step.is-simple .el-step__head) { padding-right: 4px; }
  .task-body :deep(.el-step.is-simple .el-step__title) { font-size: .77rem; }
  .task-body :deep(.el-step.is-simple .el-step__arrow) { min-width: 14px; }
}
@media (max-width: 365px) {
  .task-body :deep(.el-step.is-simple .el-step__head) { display: none; }
}
</style>
