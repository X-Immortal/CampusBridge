<script setup lang="ts">
import { ShieldCheck } from '@lucide/vue'
import type { RouteLocationRaw } from 'vue-router'
import BackLink from './BackLink.vue'

defineProps<{ title: string; fallback?: RouteLocationRaw }>()
</script>

<template>
  <header class="editor-header" :class="{ 'editor-header--compact': !fallback }">
    <BackLink v-if="fallback" :fallback="fallback" label="返回" icon-only />
    <h1>{{ title }}</h1>
    <span class="editor-header__notice">
      <ShieldCheck :size="16" aria-hidden="true" />请勿留联系方式，可通过私信沟通。
    </span>
    <slot />
  </header>
</template>

<style scoped>
.editor-header {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 12px;
  padding: 17px var(--editor-pad);
  border-bottom: 1px solid var(--color-divider);
  color: var(--color-text-muted);
  font-size: var(--font-size-sm);
}
.crumb-back { padding: 8px; margin-left: -8px; }
.crumb-back:hover { background: var(--color-brand-soft); }
h1 { font-size: 20px; line-height: 1.5; margin: 0 auto 0 0; color: var(--color-text); }
.editor-header__notice { display: inline-flex; gap: 6px; align-items: center; }
.editor-header--compact { padding: 0 0 14px; border: 0; }
.editor-header--compact h1 { font-size: var(--font-size-lg); }
@media (min-width: 901px) and (max-height: 800px) {
  .editor-header:not(.editor-header--compact) { padding-block: 12px; }
}
@media (max-width: 610px) {
  .editor-header:not(.editor-header--compact) { padding-block: 12px; gap: 4px 8px; }
  h1 { font-size: 18px; }
  .editor-header__notice { order: 1; width: 100%; }
}
</style>
