<script setup lang="ts">
import UnavailableContent from '@/components/shared/UnavailableContent.vue'
</script>

<template>
  <main class="not-found">
    <UnavailableContent heading="找不到这个页面" />
  </main>
</template>

<style scoped>
.not-found { min-height: 100svh; padding: 20px; display: grid; place-items: center; }
.unavailable {
  width: min(100%, 460px);
  border: var(--sheet-border);
  border-radius: var(--sheet-radius);
  background: var(--sheet-bg);
  box-shadow: var(--sheet-shadow);
}
</style>
