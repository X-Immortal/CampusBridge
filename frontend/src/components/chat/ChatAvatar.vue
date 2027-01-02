<script setup lang="ts">
import UserAvatar from '@/components/shared/UserAvatar.vue'

defineProps<{ userId?: string | null; name?: string | null; src?: string | null; own?: boolean }>()
</script>

<template>
  <UserAvatar class="chat-avatar" :src="src" :name="name" :data-tone="own ? 'self' : Number.parseInt(userId?.slice(-1) ?? '0', 16) % 4" />
</template>

<style scoped>
.chat-avatar { width: var(--chat-avatar-size, 42px); height: var(--chat-avatar-size, 42px); font-size: calc(var(--chat-avatar-size, 42px) * .41); }
.chat-avatar[data-tone="0"] { --tint: #fde1d3; --ink: #924c26; }
.chat-avatar[data-tone="1"] { --tint: #d9e5ff; --ink: #3d5486; }
.chat-avatar[data-tone="2"] { --tint: #cce6e2; --ink: #27655e; }
.chat-avatar[data-tone="3"] { --tint: #f6e6b8; --ink: #794d10; }
.chat-avatar[data-tone="self"] { --tint: #e8d4f1; --ink: var(--color-brand); }
.chat-avatar :deep(.user-avatar__fallback) { border: 0; background: var(--tint); color: var(--ink); }
</style>
