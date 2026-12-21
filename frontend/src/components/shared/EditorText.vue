<script setup lang="ts">
import LimitedInput from './LimitedInput.vue'

defineProps<{
  titleLabel: string
  bodyField: 'description' | 'content'
  bodyLabel: string
  placeholder: string
  maxlength: number
  minRows: number
}>()
const title = defineModel<string>('title', { set: value => value?.replace(/[\r\n]+/g, ' ') })
const body = defineModel<string>('body')
</script>

<template>
  <el-form-item class="writing writing--title" prop="title">
    <LimitedInput
      v-model="title" type="textarea" resize="none" :autosize="{ minRows: 1 }" maxlength="100"
      :aria-label="titleLabel" aria-required="true" :placeholder="titleLabel"
      @keydown.enter="!$event.isComposing && $event.preventDefault()"
    />
  </el-form-item>
  <el-form-item class="writing writing--body" :prop="bodyField">
    <LimitedInput
      v-model="body" type="textarea" resize="none" :autosize="{ minRows }"
      :maxlength="maxlength" :aria-label="bodyLabel" aria-required="true" :placeholder="placeholder"
    />
  </el-form-item>
</template>

<style scoped>
.writing { margin: 0; }
.writing--title { border-bottom: 1px solid var(--color-divider); }
.writing--title:focus-within { border-color: var(--color-brand); }
.writing--body { margin-top: 16px; }
.writing :deep(.el-textarea__inner) {
  border-radius: 0;
  padding: 0 0 12px;
  line-height: 1.8;
  font-size: var(--font-size-base);
  color: var(--color-text-secondary);
  box-shadow: none;
  caret-color: var(--color-brand);
}
.writing :deep(.el-textarea__inner::placeholder) { color: var(--color-text-muted); }
.writing--title :deep(.el-textarea__inner) {
  color: var(--color-text);
  font-size: var(--editor-title-size, var(--font-size-xl));
  font-weight: 700;
  line-height: 1.45;
}
.writing :deep(.el-input__count) { right: 0; bottom: 0; line-height: 1; }
.writing.is-error { margin-bottom: 20px; }
.writing.is-error :deep(.el-textarea__inner) { box-shadow: none; }
</style>
