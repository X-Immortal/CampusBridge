<script setup lang="ts">
import { uuid } from '../uuid'
import { ref } from 'vue'
import { taskDetail } from '../fixtures'
import TaskNotes from '@/components/task/TaskNotes.vue'
import VerificationDetails from '@/components/account/VerificationDetails.vue'
import ReviewActions from '@/components/admin/ReviewActions.vue'
import PostTagInput from '@/components/community/PostTagInput.vue'
import PostCommentComposer from '@/components/community/PostCommentComposer.vue'
import ImagePicker from '@/components/shared/ImagePicker.vue'

defineProps<{ subject: string }>()
const task = ref(taskDetail({
  myRole: 'PROVIDER', providerId: uuid(2), status: 'IN_PROGRESS', routeHint: '仅合作双方可见', rewardDescription: '公开说明'
}))
const busy = ref(false)
const reason = ref('')
const submitted = ref('')
const tags = ref<string[]>([])
const open = ref(true)
const text = ref('')
const files = ref<File[]>([])
</script>

<template>
  <template v-if="subject === 'TaskNotes'">
    <TaskNotes :task="task" />
    <button @click="task.status = 'CANCELLED'">取消任务</button>
    <button @click="task.myRole = 'REQUESTER'">切换为发布人</button>
  </template>
  <VerificationDetails v-else-if="subject === 'VerificationDetails'"
    :verification="{
      id: uuid(1), userId: uuid(2), realName: '测试同学', status: 'PENDING', studentNumber: '12345678', school: '测试大学',
      evidenceUrl: `/api/v1/verifications/${uuid(1)}/image`, department: null, createdAt: '2026-12-13T12:00:00',
      rejectReason: null, reviewedAt: null, reviewerId: null
    }" />
  <template v-else-if="subject === 'ReviewActions'">
    <ReviewActions v-model:reason="reason" :busy="busy" :reason-limit="10" @reject="submitted = $event" />
    <button @click="busy = !busy">切换提交状态</button>
    <output>{{ submitted }}</output>
  </template>
  <template v-else-if="subject === 'PostTagInput'">
    <PostTagInput v-model="tags" v-model:open="open" :suggestions="['图书馆']" :disabled="false" />
    <output>{{ tags.join(',') }}</output>
  </template>
  <template v-else-if="subject === 'PostCommentComposer'">
    <PostCommentComposer v-model="text" :expanded="open" :busy="false" @expand="open = true" @close="open = false"
      @submit="submitted = text" />
    <output>{{ submitted }}</output>
  </template>
  <template v-else-if="subject === 'ImagePicker'">
    <ImagePicker v-model="files" :limit="2" />
    <output>{{ files.map(file => file.name).join(',') }}</output>
  </template>
</template>
