<script setup lang="ts">
defineProps<{ label?: string }>()
</script>

<template>
  <span class="activity" role="status">{{ label || '正在思考' }}</span>
</template>

<style scoped>
.activity {
  display: inline-flex;
  align-items: center;
  align-self: flex-start;
  gap: 9px;
  font-size: var(--font-size-base);
  font-weight: 600;
  color: var(--color-brand);
}
.activity::before { content: ''; width: 8px; height: 8px; border-radius: 50%; background: currentColor; }
@media (prefers-reduced-motion: no-preference) and (forced-colors: none) {
  .activity::before { animation: pulse 1.6s ease-in-out infinite; }
  @keyframes pulse {
    50% { transform: scale(0.8); box-shadow: 0 0 0 5px var(--color-brand-glow); }
  }
}
</style>
