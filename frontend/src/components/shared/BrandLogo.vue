<script setup lang="ts">
import retroMark from '@/assets/brand/retro.svg'
import modernMark from '@/assets/brand/modern.svg'
import retroWordmark from '@/assets/brand/wordmark-retro.svg'
import modernWordmark from '@/assets/brand/wordmark-modern.svg'
import { useUiStyle } from '@/composables/theme'

const { style } = useUiStyle()
</script>

<template>
  <span class="brand-logo">
    <img :src="style === 'retro' ? retroMark : modernMark" width="36" height="36" alt="" />
    <img class="brand-logo__wordmark" :src="style === 'retro' ? retroWordmark : modernWordmark" alt="CampusBridge" />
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
