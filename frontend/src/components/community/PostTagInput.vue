<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { X } from '@lucide/vue'
import { maxPostTagLength, maxPostTags } from '@/constants/community'

const props = defineProps<{ suggestions: readonly string[]; disabled: boolean }>()
const open = defineModel<boolean>('open', { required: true })
const entry = ref<HTMLInputElement>()
const tags = defineModel<string[]>({ required: true })
const input = ref('')
const error = ref('')

const remaining = computed(() => props.suggestions.filter(tag => !tags.value.includes(tag)))
watch(open, visible => {
  if (!visible) return
  entry.value?.focus({ preventScroll: true })
  entry.value?.closest('.topic-input')?.scrollIntoView({ block: 'nearest' })
}, { flush: 'post' })

function add(raw: string) {
  const tag = raw.trim().replace(/^#+/, '').trim()
  error.value = ''
  if (!tag || tags.value.includes(tag)) return true
  if ([...tag].length > maxPostTagLength) {
    error.value = '每个话题最多 20 字'
    return false
  }
  if (tags.value.length >= maxPostTags) {
    error.value = '最多添加 5 个话题'
    return false
  }
  tags.value = [...tags.value, tag]
  return true
}

function commit() {
  if (!add(input.value)) return false
  input.value = ''
  entry.value?.focus()
  return true
}

function enter(event: KeyboardEvent) {
  if (event.isComposing) return
  event.preventDefault()
  commit()
}

function remove(tag: string) {
  tags.value = tags.value.filter(item => item !== tag)
  error.value = ''
}

defineExpose({ commit, pending: computed(() => input.value.trim()) })
</script>

<template>
  <div v-if="tags.length" class="topic-list" aria-label="已选话题">
    <button
      v-for="tag in tags" :key="tag" type="button" :aria-label="'移除话题 ' + tag"
      :disabled="disabled" @click="remove(tag)"
    >#{{ tag }} <X :size="14" /></button>
  </div>
  <div v-if="open" class="topic-input" @keydown.esc.stop="!$event.isComposing && (open = false)">
    <div class="topic-entry">
      <span aria-hidden="true">#</span>
      <input
        ref="entry" v-model="input" :disabled="disabled" type="text"
        aria-label="自定义话题" placeholder="输入话题，回车添加"
        :aria-invalid="Boolean(error)" @input="error = ''" @keydown.enter="enter"
      />
      <button type="button" :disabled="disabled || !input.trim()" @click="commit">添加</button>
      <button type="button" aria-label="收起话题" :disabled="disabled" @click="open = false"><X :size="16" /></button>
    </div>
    <p v-if="error" role="status">{{ error }}</p>
    <div v-if="remaining.length && tags.length < maxPostTags" class="suggestions" aria-label="推荐话题">
      <button
        v-for="tag in remaining" :key="tag" type="button" :disabled="disabled" @click="add(tag)"
      >#{{ tag }}</button>
    </div>
  </div>
</template>

<style scoped>
.topic-input, .topic-list { margin: 0 var(--editor-pad) 16px; font-size: var(--font-size-sm); }
.topic-list, .suggestions, .topic-entry { display: flex; align-items: center; gap: 8px; }
.topic-list, .suggestions { flex-wrap: wrap; }
button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 6px;
  border: 0;
  color: var(--color-text-secondary);
  background: transparent;
  overflow-wrap: anywhere;
}
button:not(:disabled):hover { color: var(--color-brand); }
.topic-list button { padding-inline: 12px; background: var(--color-brand-soft); color: var(--color-brand); border-radius: 99px; }
.topic-list button:hover { background: var(--color-brand-soft-hover); }
.topic-input { scroll-margin-block: var(--header-offset, 60px) 16px; padding: 12px 14px; border-radius: var(--radius-control); background: var(--color-surface-subtle); }
.topic-entry, .topic-entry button:first-of-type { color: var(--color-brand); }
.topic-entry input {
  flex: 1;
  min-width: 0;
  height: 32px;
  padding: 0 4px;
  border: 0;
  border-bottom: 1px solid var(--color-border);
  outline: none;
  color: var(--color-text);
  background: transparent;
}
.topic-entry input:focus { border-color: var(--color-brand); }
.suggestions { margin-top: 10px; gap: 4px 8px; }
p { margin: 6px 0 0; color: var(--color-danger-text); }
</style>
