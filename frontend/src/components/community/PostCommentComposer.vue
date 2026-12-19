<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'

const props = defineProps<{
  expanded: boolean
  busy: boolean
  replyTo?: string
}>()
const content = defineModel<string>({ default: '' })
const emit = defineEmits<{ expand: []; close: []; submit: [] }>()
const input = ref<HTMLTextAreaElement>()
const limit = 2000
const placeholder = computed(() => props.replyTo ? `回复 @${props.replyTo}` : '写下你的评论…')
const canSend = computed(() => !props.busy && !!content.value.trim() && content.value.length <= limit)

function revealEditor() {
  input.value?.form?.scrollIntoView({ block: 'nearest' })
}

function closeOnEscape(event: KeyboardEvent) {
  if (event.isComposing || props.busy) return
  input.value?.blur()
  emit('close')
}

onMounted(() => {
  if (!props.replyTo) return
  input.value?.focus({ preventScroll: true })
  revealEditor()
})

watch(() => props.expanded, expanded => {
  if (expanded) revealEditor()
}, { flush: 'post' })
</script>

<template>
  <form class="composer" :class="{ 'is-expanded': expanded }" @submit.prevent="canSend && emit('submit')">
    <div class="field">
      <textarea
        ref="input"
        v-model="content"
        :aria-label="replyTo ? placeholder : '写评论'"
        :placeholder="placeholder"
        :maxlength="limit"
        :readonly="busy"
        rows="1"
        @focus="emit('expand')"
        @keydown.esc="closeOnEscape"
      />
      <output v-if="expanded && content.length >= limit - 100" class="tabular">{{ content.length }} / {{ limit }}</output>
    </div>
    <div v-if="expanded" class="composer-actions">
      <el-button text :disabled="busy" @click="emit('close')">{{ replyTo ? '取消' : '收起' }}</el-button>
      <el-button native-type="submit" type="primary" :disabled="!canSend">{{ replyTo ? '回复' : '发表评论' }}</el-button>
    </div>
  </form>
</template>

<style scoped>
.field {
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
}

.is-expanded .field {
  background: var(--color-surface);
}

.field:focus-within {
  border-color: var(--color-brand);
  outline: 2px solid var(--color-brand-soft);
}

textarea {
  display: block;
  box-sizing: border-box;
  width: 100%;
  height: 40px;
  padding: 9px 13px;
  border: 0;
  border-radius: inherit;
  background: transparent;
  color: var(--color-text);
  font: inherit;
  font-size: 0.875rem;
  line-height: 22px;
  resize: none;
}

textarea:focus {
  outline: none;
}

textarea::placeholder {
  color: var(--color-text-muted);
}

.is-expanded textarea {
  field-sizing: content;
  height: auto;
  min-height: 84px;
  max-height: 216px;
}

output {
  display: block;
  padding: 0 13px 6px;
  color: var(--color-text-muted);
  font-size: var(--font-size-xs);
  text-align: right;
}

.composer-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 10px;
}

.composer {
  scroll-margin-block: calc(var(--header-offset) + 12px) 16px;
}

@media (pointer: coarse) {
  textarea {
    font-size: 1rem;
  }

  .composer-actions .el-button {
    min-height: 44px;
  }
}
</style>
