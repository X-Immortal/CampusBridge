<script setup lang="ts">
import { Grid2x2, Sparkles } from '@lucide/vue'
import { useUiStyle, type UiStyle } from '@/composables/theme'

withDefaults(defineProps<{ block?: boolean }>(), { block: false })

const { style, setStyle } = useUiStyle()

const options: { value: UiStyle; label: string; title: string; icon: typeof Grid2x2 }[] = [
  { value: 'retro', label: '复古', title: '切换为复古纸面风格', icon: Grid2x2 },
  { value: 'modern', label: '现代', title: '切换为现代扁平风格', icon: Sparkles }
]
</script>

<template>
  <div class="style-switcher" :class="{ 'style-switcher--block': block }" role="group" aria-label="界面风格">
    <button
      v-for="item in options"
      :key="item.value"
      type="button"
      class="style-switcher__btn"
      :class="{ 'is-active': style === item.value }"
      :aria-pressed="style === item.value"
      :title="item.title"
      @click="setStyle(item.value)"
    >
      <component :is="item.icon" :size="13" aria-hidden="true" />
      <span>{{ item.label }}</span>
    </button>
  </div>
</template>

<style scoped>
.style-switcher {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  height: 32px;
  padding: 2px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  flex-shrink: 0;
}

:root[data-style='retro'] .style-switcher {
  background: var(--color-surface-subtle);
  border: 1.5px solid var(--color-border-ink);
  box-shadow: var(--shadow-xs);
}

.style-switcher--block {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  width: 100%;
  height: auto;
  padding: 3px;
}

.style-switcher__btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  height: 26px;
  padding: 0 9px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-secondary);
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  white-space: nowrap;
  transition: background-color var(--transition-fast), color var(--transition-fast),
    border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.style-switcher--block .style-switcher__btn {
  height: 28px;
}

.style-switcher__btn:hover {
  color: var(--color-text);
}

.style-switcher__btn.is-active {
  background: var(--color-surface);
  color: var(--color-text);
  border-color: var(--color-border-ink);
}

:root[data-style='modern'] .style-switcher__btn.is-active {
  background: var(--color-surface-subtle);
  color: var(--color-brand);
  border-color: var(--color-brand-border);
}
</style>
