<script setup lang="ts">
import mark from '@/assets/brand/modern.svg'
import wordmark from '@/assets/brand/wordmark-modern.svg'
</script>

<template>
  <span class="brand-logo">
    <img class="brand-logo__mark" :src="mark" width="36" height="36" alt="" />
    <img class="brand-logo__wordmark" :src="wordmark" alt="CampusBridge" />
  </span>
</template>

<style scoped>
.brand-logo {
  display: inline-flex;
  align-items: center;
  column-gap: calc(8px * var(--brand-logo-scale, 1));
}

.brand-logo__mark {
  width: calc(36px * var(--brand-logo-scale, 1));
  height: auto;
}

.brand-logo__wordmark {
  display: var(--brand-wordmark-display, block);
  width: calc(148px * var(--brand-logo-scale, 1));
  height: auto;
}
</style>
