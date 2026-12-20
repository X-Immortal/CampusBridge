<script setup lang="ts">
defineProps<{ text?: string; illustrated?: boolean }>()
</script>

<template>
  <div class="empty-state">
    <img v-if="illustrated" src="@/assets/illustrations/paper-boat.svg" alt="" width="212" height="118" />
    <p class="empty-state__text"><slot>{{ text ?? '暂无内容' }}</slot></p>
    <slot name="action" />
  </div>
</template>

<style scoped>
.empty-state {
  display: grid;
  justify-items: center;
  gap: 10px;
  padding: 34px 16px;
  text-align: center;
}

.empty-state img {
  width: min(100%, clamp(144px, 13.6vw, 200px));
  height: auto;
}

.empty-state__text {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-muted);
}
</style>
