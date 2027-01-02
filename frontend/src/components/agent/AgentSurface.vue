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
  overflow-wrap: anywhere;
  container-type: inline-size;
  padding: 3px;
  color: var(--color-text);
  font: var(--font-size-base)/1.55 var(--font-sans);
  accent-color: var(--color-brand);

  --a2ui-color-background: var(--color-surface);
  --a2ui-color-on-background: var(--color-text);
  --a2ui-color-surface: var(--color-surface-subtle);
  --a2ui-color-on-surface: var(--color-text);
  --a2ui-color-primary: var(--color-brand);
  --a2ui-color-primary-hover: var(--color-brand-hover);
  --a2ui-color-on-primary: var(--color-text-on-primary);
  --a2ui-color-secondary: var(--color-surface-muted);
  --a2ui-color-secondary-hover: var(--color-surface-hover);
  --a2ui-color-on-secondary: var(--color-text-secondary);
  --a2ui-color-input: var(--color-surface);
  --a2ui-color-on-input: var(--color-text);
  --a2ui-color-border: var(--color-border);
  --a2ui-border-radius: var(--radius-control);

  --a2ui-font-size: var(--font-size-base);
  --a2ui-font-size-xs: 0.8125rem;
  --a2ui-font-size-s: var(--font-size-sm);
  --a2ui-font-size-l: 1rem;
  --a2ui-font-size-xl: var(--font-size-lg);
  --a2ui-font-size-2xl: 1.25rem;
  --a2ui-line-height-headings: 1.4;
  --a2ui-line-height-body: 1.6;
  --a2ui-text-caption-color: var(--color-text-muted);
  --a2ui-text-a-color: var(--color-brand);
  --a2ui-icon-size: 1.25rem;
  --a2ui-icon-color: var(--color-brand);
  --a2ui-image-border-radius: var(--radius-control);

  --a2ui-column-gap: 16px;
  --a2ui-row-gap: 8px 12px;
  --a2ui-divider-spacing: 0;
  --a2ui-divider-border: 1px solid var(--color-divider);
  --a2ui-list-gap: 6px;
  --a2ui-list-padding: 1.5em;
  --a2ui-card-margin: 0;
  --a2ui-card-padding: clamp(14px, 3cqi, 22px);
  --a2ui-card-background: transparent;
  --a2ui-card-border-radius: 16px;
  --a2ui-card-border: var(--card-border);
  --a2ui-card-box-shadow: none;
  --a2ui-tabs-border: 1px solid var(--color-border);
  --a2ui-tabs-content-padding: 12px 0 0;

  --a2ui-spacing-xs: 6px;
  --a2ui-label-font-weight: 600;
  --a2ui-slider-label-font-weight: var(--a2ui-label-font-weight);
  --a2ui-datetimeinput-label-font-weight: var(--a2ui-label-font-weight);
  --a2ui-textfield-padding: 8px 11px;
  --a2ui-datetimeinput-padding: var(--a2ui-textfield-padding);
  --a2ui-datetimeinput-border-radius: var(--radius-control);
  --a2ui-choicepicker-gap: 8px;
  --a2ui-choicepicker-filter-padding: var(--a2ui-textfield-padding);
  --a2ui-choicepicker-filter-margin-bottom: 0;
  --a2ui-choicepicker-chip-padding: 7px clamp(4px, 1.3cqi, 10px);
  --a2ui-choicepicker-chip-border-radius: 10px;
  --a2ui-choicepicker-chip-background: var(--color-surface);
  --a2ui-choicepicker-chip-background-selected: var(--color-brand-soft);
  --a2ui-choicepicker-chip-font-size: var(--font-size-sm);
  --a2ui-checkbox-margin: 0;
  --a2ui-checkbox-gap: 8px;
  --a2ui-checkbox-label-font-weight: 400;
  --a2ui-slider-margin: 0;

  --a2ui-textfield-color-error: var(--color-danger);
  --a2ui-datetimeinput-color-error: var(--color-danger);
  --a2ui-choicepicker-color-error: var(--color-danger);
  --a2ui-checkbox-color-error: var(--color-danger);
  --a2ui-slider-color-error: var(--color-danger);

  --a2ui-button-margin: 0;
  --a2ui-button-padding: 7px 18px;
  --a2ui-button-background: var(--color-surface);
  --a2ui-button-border-radius: var(--radius-pill);
  --a2ui-button-font-weight: 500;
}

.agent-surface :deep(.a2ui-text :is(h1, h2, h3, h4, h5)) { font-weight: 600; }
.agent-surface :deep(.a2ui-text p) { white-space: pre-line; }
.agent-surface :deep(.a2ui-text p + p) { margin-top: 0.55em; }
.agent-surface :deep(.a2ui-text-caption em) { font-style: normal; }
.agent-surface :deep(a2ui-basic-column > a2ui-basic-text + a2ui-basic-text > .a2ui-text-caption) {
  margin-top: calc(6px - var(--a2ui-column-gap));
}
.agent-surface :deep(.a2ui-card) {
  --a2ui-font-size-xl: 1.125rem;
}
.agent-surface :deep(.a2ui-card .a2ui-card) { --a2ui-card-padding: 12px; }
.agent-surface :deep(a2ui-basic-text:has(.a2ui-text-body) + :is(a2ui-choicepicker, a2ui-basic-textfield, a2ui-datetimeinput, a2ui-slider, a2ui-checkbox)) {
  padding-top: 18px;
  border-top: 1px solid var(--color-divider);
}
.agent-surface :deep(.a2ui-card a2ui-basic-column > a2ui-basic-text > .a2ui-text-body) {
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  line-height: 1.75;
}
.agent-surface :deep(.a2ui-text-body strong) { color: var(--color-text); }
.agent-surface :deep(a2ui-basic-text:has(:is(h1, h2, h3, h4, h5)) + a2ui-basic-text > .a2ui-text-body) {
  margin-top: calc(7px - var(--a2ui-column-gap));
}
.agent-surface :deep(div.a2ui-list) { --a2ui-list-padding: 0; }
.agent-surface :deep(.a2ui-list-horizontal) { flex-wrap: wrap; }
.agent-surface :deep(.a2ui-list li::marker) { color: var(--color-text-muted); }
.agent-surface :deep(a2ui-icon) { display: inline-flex; align-items: center; }

/* 纵向内容末尾的连续按钮按可用宽度并排。 */
.agent-surface :deep(a2ui-basic-column:has(> a2ui-basic-button + a2ui-basic-button:last-child)) {
  flex-flow: row wrap;
  justify-content: flex-end;
  column-gap: 10px;
}
.agent-surface :deep(a2ui-basic-column:has(> a2ui-basic-button + a2ui-basic-button:last-child) > :not(a2ui-basic-button)) {
  flex-basis: 100%;
  min-width: 0;
}
.agent-surface :deep(a2ui-basic-column:has(> a2ui-basic-button + a2ui-basic-button:last-child) > a2ui-basic-text) { display: block; }
.agent-surface :deep(a2ui-basic-button) { max-width: 100%; }
.agent-surface :deep(a2ui-basic-column > :not(a2ui-basic-button) + a2ui-basic-button:last-child) { text-align: end; }
.agent-surface :deep(a2ui-basic-row:has(> a2ui-basic-button):not(:has(> :not(a2ui-basic-button)))) {
  justify-content: flex-end;
}

/* 窄栏按整项换行，保留模型指定的权重和对齐方式。 */
.agent-surface :deep(a2ui-basic-row) { align-items: center; flex-wrap: wrap; }
.agent-surface :deep(a2ui-basic-row > *) { max-width: 100%; }
.agent-surface :deep(a2ui-basic-row > :is(a2ui-basic-textfield, a2ui-datetimeinput, a2ui-choicepicker, a2ui-basic-column, a2ui-card)) {
  flex: 1 1 10rem;
  min-width: min(100%, 10rem);
}
.agent-surface :deep(a2ui-basic-row:has(> a2ui-icon:first-child + a2ui-basic-text:last-child)) {
  flex-wrap: nowrap;
  gap: 8px;
}
.agent-surface :deep(.a2ui-date-time-inputs) { flex-wrap: wrap; }
.agent-surface :deep(.a2ui-date-time-input) { flex: 1 1 8.25rem; }
.agent-surface :deep(.a2ui-tab-bar) { gap: 18px; overflow-x: auto; }
.agent-surface :deep(.a2ui-tab-button) { flex: none; padding: 6px 2px 9px; margin-bottom: 0; }
.agent-surface :deep(.a2ui-tab-button:focus-visible) { outline-offset: -2px; }
.agent-surface :deep(.a2ui-tab-button-active) { font-weight: 600; }

.agent-surface :deep(:is(.a2ui-textfield, .a2ui-filter-input, .a2ui-date-time-input)) {
  font-size: 0.875rem;
  line-height: 1.5;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.agent-surface :deep(:is(.a2ui-textfield, .a2ui-filter-input, .a2ui-date-time-input):focus:not(.a2ui-invalid)) {
  outline: none;
  border-color: var(--color-brand-light-3);
  box-shadow: 0 0 0 3px var(--color-brand-glow);
}
.agent-surface :deep(textarea.a2ui-textfield) {
  width: 100%;
  min-height: 5rem;
  field-sizing: content;
  resize: none;
}
/* 按选择器实际宽度排列选项，窄栏和长选项可独占一行。 */
.agent-surface :deep(a2ui-basic-column > a2ui-choicepicker:has(> label + .a2ui-chips-group)) {
  flex-flow: row wrap;
  align-items: center;
  column-gap: 16px;
}
.agent-surface :deep(a2ui-choicepicker > label:has(+ .a2ui-chips-group)) {
  flex: 1 1 10rem;
  min-width: 0;
  cursor: default;
}
.agent-surface :deep(.a2ui-chips-group) {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, clamp(3.6rem, 19cqi, 9rem)), auto));
  min-width: 0;
}
.agent-surface :deep(a2ui-basic-column > a2ui-choicepicker > label + .a2ui-chips-group) { flex: 3 1 28rem; }
.agent-surface :deep(.a2ui-chip) {
  min-height: 38px;
  color: var(--color-text-secondary);
  line-height: 1.5;
  text-wrap: balance;
  overflow-wrap: anywhere;
}
.agent-surface :deep(.a2ui-chip.a2ui-chip-selected) {
  font-weight: 600;
  color: var(--color-brand);
  border-color: var(--color-brand);
}
.agent-surface :deep(.a2ui-chip[aria-pressed=false]:hover:enabled) { border-color: var(--color-brand-border); }
.agent-surface :deep(.a2ui-options-group) { flex-flow: row wrap; }
.agent-surface :deep(.a2ui-option-label) {
  padding: 6px 10px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  font-weight: 400;
}
.agent-surface :deep(.a2ui-option-label:hover) { border-color: var(--color-brand-border); }
.agent-surface :deep(.a2ui-option-label:has(:checked)) {
  color: var(--color-brand);
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
}
.agent-surface :deep(input:is([type=checkbox], [type=radio], [type=range])) { margin: 0; flex: none; }
.agent-surface :deep(.a2ui-slider-value) { color: var(--color-brand); font-variant-numeric: tabular-nums; }
.agent-surface :deep(.a2ui-button) { min-height: 36px; max-width: 100%; white-space: normal; }
.agent-surface :deep(.a2ui-button-borderless .a2ui-text) { color: var(--color-brand); }
.agent-surface :deep(.a2ui-button .a2ui-text) { --a2ui-font-size-m: 0.875rem; }
.agent-surface :deep(.a2ui-button .a2ui-icon) { color: inherit; }
</style>
