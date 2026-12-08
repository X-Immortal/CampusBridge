<script setup lang="ts">
import { ref } from 'vue'
import { Plus, X } from '@lucide/vue'
import { maxPostTagLength, maxPostTags } from '@/constants/community'

defineProps<{ suggestions: readonly string[] }>()
const tags = defineModel<string[]>({ required: true })
const input = ref('')
const error = ref('')

function add(raw: string) {
  const tag = raw.trim()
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
  return true
}

function enter(event: KeyboardEvent) {
  if (event.isComposing) return
  event.preventDefault()
  commit()
}

function toggle(tag: string) {
  if (tags.value.includes(tag)) {
    tags.value = tags.value.filter(item => item !== tag)
    error.value = ''
  } else add(tag)
}

defineExpose({ commit })
</script>

<template>
  <div class="topic-input">
    <div v-if="tags.length" class="topic-input__choices" aria-label="已选话题">
      <button v-for="tag in tags" :key="tag" type="button" class="topic-pill" :aria-label="'移除话题 ' + tag" @click="toggle(tag)">
        #{{ tag }} <X :size="13" aria-hidden="true" />
      </button>
    </div>
    <div class="topic-input__entry">
      <input
        v-model="input" type="text" aria-label="自定义话题" placeholder="输入话题，回车添加"
        :aria-invalid="Boolean(error)" @input="error = ''" @keydown.enter="enter"
      />
      <button type="button" class="quiet-control" :disabled="!input.trim()" @click="commit">
        <Plus :size="15" aria-hidden="true" /> 添加
      </button>
      <span class="muted tabular">{{ tags.length }}/{{ maxPostTags }}</span>
    </div>
    <p v-if="error" class="topic-input__error" role="status">{{ error }}</p>
    <div class="topic-input__choices" aria-label="推荐话题">
      <button
        v-for="tag in suggestions" :key="tag" type="button" class="topic-pill"
        :aria-pressed="tags.includes(tag)" @click="toggle(tag)"
      >#{{ tag }}</button>
    </div>
  </div>
</template>

<style scoped>
.topic-input { width: 100%; display: grid; gap: 8px; line-height: 1.4; }
.topic-input__entry, .topic-input__choices { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.topic-input input {
  flex: 1 1 160px;
  min-width: 0;
  min-height: 34px;
  padding-inline: 9px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  background: var(--color-surface);
}
.topic-input__error { margin: 0; color: var(--color-danger-text); }
</style>
