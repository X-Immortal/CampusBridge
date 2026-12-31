<script setup lang="ts">
import '@fontsource/material-icons'
import '@a2ui/lit/v0_9'
import type { Surface } from '@/composables/agent/surface'

defineProps<{ surface: Surface; readonly: boolean }>()
</script>

<template>
  <component :is="'a2ui-surface'" class="agent-surface a2ui-light" :surface.prop="surface.model" :inert="readonly" />
</template>

<style scoped>
.agent-surface {
  display: block;
  overflow: auto;
  padding: 2px;
  accent-color: var(--color-brand);
  overflow-wrap: anywhere;
  --a2ui-color-background: var(--color-surface);
  --a2ui-color-on-background: var(--color-text);
  --a2ui-color-surface: var(--color-surface-subtle);
  --a2ui-color-on-surface: var(--color-text);
  --a2ui-color-primary: var(--color-brand);
  --a2ui-color-primary-hover: var(--color-brand-hover);
  --a2ui-color-on-primary: var(--color-text-on-primary);
  --a2ui-color-secondary: var(--color-surface-muted);
  --a2ui-color-on-secondary: var(--color-text-secondary);
  --a2ui-color-input: var(--color-surface);
  --a2ui-color-on-input: var(--color-text);
  --a2ui-color-border: var(--color-border);
  --a2ui-slider-margin: 0;
  --a2ui-checkbox-margin: 0;
  --a2ui-border-radius: var(--radius-control);
}
</style>
