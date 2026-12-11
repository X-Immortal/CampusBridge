<script setup lang="ts">
import mark from '@/assets/brand/modern.svg'
import wordmark from '@/assets/brand/wordmark-modern.svg'
</script>

<template>
  <span class="brand-logo">
    <img :src="mark" width="36" height="36" alt="" />
    <img class="brand-logo__wordmark" :src="wordmark" alt="CampusBridge" />
  </span>
</template>

<style scoped>
.brand-logo {
  display: inline-flex;
  align-items: center;
  column-gap: 8px;
}

.brand-logo__wordmark {
  display: var(--brand-wordmark-display, block);
  width: 148px;
  height: auto;
}
</style>
