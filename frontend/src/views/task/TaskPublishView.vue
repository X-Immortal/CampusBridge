<script setup lang="ts">
import TaskVerificationGate from '@/components/task/TaskVerificationGate.vue'
import TaskPublisher from '@/components/task/TaskPublisher.vue'
import { useSessionStore } from '@/stores/session'

const session = useSessionStore()
</script>

<template>
  <TaskVerificationGate v-if="!session.identity?.verified" />
  <TaskPublisher v-else />
</template>
