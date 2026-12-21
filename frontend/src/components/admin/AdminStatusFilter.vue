<script setup lang="ts" generic="T extends string">
import { computed } from 'vue'

defineProps<{ label: string; options: Record<T, string>; all?: boolean }>()
const status = defineModel<T>()
const emit = defineEmits<{ change: [] }>()
const selected = computed({
  get: () => status.value ?? '',
  set: (value: T | '') => {
    status.value = value || undefined
    emit('change')
  }
})
</script>

<template>
  <el-radio-group v-model="selected" class="status-filter" :aria-label="label">
    <el-radio-button v-if="all" value="" @click="!status && emit('change')">全部状态</el-radio-button>
    <el-radio-button v-for="(text, value) in options" :key="value" :value="value"
      @click="value === status && emit('change')">{{ text }}</el-radio-button>
  </el-radio-group>
</template>

<style scoped>
.status-filter { gap: 2px; }
.status-filter .el-radio-button {
  --el-radio-button-checked-text-color: var(--color-brand);
  padding: 6px 12px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  transition: color var(--transition-fast), background-color var(--transition-fast), border-color var(--transition-fast);
}
.el-radio-button:hover { color: var(--color-text); background: var(--color-surface-hover); }
.el-radio-button.is-active {
  color: var(--color-brand);
  font-weight: 700;
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
}
@media (max-width: 480px) {
  .status-filter .el-radio-button { padding-inline: 6px; }
}
</style>
