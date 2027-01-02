<script setup lang="ts">
import { computed } from 'vue'
import { Check, ChevronDown, ShieldCheck } from '@lucide/vue'

const props = defineProps<{ confirm: boolean; disabled: boolean }>()
const emit = defineEmits<{ change: [confirm: boolean]; open: [] }>()
const manual = { confirm: true, label: '逐项确认', hint: '发布任务、接单、验收等需你先确认。' }
const direct = { confirm: false, label: '直接办理', hint: '助手直接执行重要操作，不再询问。' }
const label = computed(() => props.confirm ? manual.label : direct.label)
</script>

<template>
  <el-dropdown trigger="click" placement="top-start" :disabled="disabled" :show-arrow="false" :offset="20"
    @visible-change="visible => visible && emit('open')">
    <button type="button" class="trigger" :class="{ direct: !confirm }" :disabled="disabled"
      :aria-label="'操作确认方式，' + label" :title="'当前对话 · ' + label">
      <ShieldCheck :size="15" aria-hidden="true" />
      {{ label }}
      <ChevronDown :size="13" aria-hidden="true" />
    </button>
    <template #dropdown>
      <el-dropdown-menu class="modes">
        <li role="presentation" class="caption">当前对话的操作确认方式</li>
        <el-dropdown-item v-for="mode in [manual, direct]" :key="mode.label" class="option"
          :class="{ selected: confirm === mode.confirm }" @click="emit('change', mode.confirm)">
          <div>
            <strong>{{ mode.label }}</strong>
            <p>{{ mode.hint }}</p>
          </div>
          <Check v-if="confirm === mode.confirm" :size="16" aria-label="当前选择" />
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<style scoped>
.trigger {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 8px;
  border: 0;
  border-radius: var(--radius-pill);
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  background: transparent;
  white-space: nowrap;
}
.trigger:hover, .trigger[aria-expanded="true"] { background: var(--color-surface-hover); }
.trigger.direct { color: var(--color-warning-text); background: var(--color-warning-bg); }
.trigger:disabled { cursor: not-allowed; }
.modes { padding: 5px; width: min(288px, 90vw); }
.caption { padding: 6px 12px 4px; font-size: var(--font-size-xs); color: var(--color-text-muted); }
.modes :deep(.option) { padding: 9px 12px; border-radius: var(--radius-control); justify-content: space-between; gap: 8px; }
strong { font-size: var(--font-size-sm); color: var(--color-text); }
p { margin: 2px 0 0; font-size: var(--font-size-xs); color: var(--color-text-muted); line-height: 1.6; }
.modes :deep(.option.selected), .selected strong { color: var(--color-brand); }
.option svg { flex: none; margin: 0; }
@media (max-width: 480px) {
  .trigger { padding-inline: 4px; gap: 3px; }
  .trigger svg:first-child { display: none; }
}
</style>
