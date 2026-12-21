<script setup lang="ts">
const value = defineModel<string>()
const editable = !window.matchMedia('(pointer: coarse)').matches
const popperOptions = {
  modifiers: [
    { name: 'preventOverflow', options: { altAxis: true, tether: false, padding: 10 } },
  ],
}
</script>

<template>
  <el-date-picker v-model="value" type="datetime" format="YYYY/MM/DD HH:mm" value-format="YYYY-MM-DDTHH:mm:ss"
    :editable="editable" :show-now="false" :popper-options="popperOptions" popper-class="deadline-picker" />
</template>

<style>
.deadline-picker.el-popper {
  border: var(--card-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-dropdown);
}
.deadline-picker .el-popper__arrow { display: none; }
.deadline-picker .el-date-picker {
  display: flex;
  flex-direction: column;
  width: min(322px, 100vw - 24px);
  max-height: calc(100dvh - 24px);
  border-radius: inherit;
}
.deadline-picker .el-picker-panel__body-wrapper { overflow: auto; }
.deadline-picker .el-date-picker__time-header { padding: 12px 10px 0; border: 0; }
.deadline-picker .el-input--small { --el-input-height: 32px; font-size: var(--font-size-sm); }
.deadline-picker .el-picker-panel__content { width: auto; margin: 0 14px 6px; }
.deadline-picker .el-date-table { font-size: var(--font-size-sm); }
.deadline-picker .el-date-table th { color: var(--color-text-muted); border-bottom: 0; }
.deadline-picker .el-time-panel { left: auto; right: 0; border-radius: var(--radius-card); }
.deadline-picker .el-picker-panel__footer {
  flex: none;
  padding: 8px 14px 12px;
  border: 0;
  border-radius: inherit;
}
.deadline-picker .el-picker-panel__footer .el-button.is-plain {
  min-width: 72px;
  height: 32px;
  font-size: var(--font-size-sm);
  background: var(--color-brand);
  border-color: transparent;
  color: var(--color-text-on-primary);
}
.deadline-picker .el-picker-panel__footer .el-button.is-plain:hover { background: var(--color-brand-hover); }
</style>
