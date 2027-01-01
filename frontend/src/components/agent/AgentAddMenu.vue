<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ImagePlus } from '@lucide/vue'
import type { ReferenceOption } from '@/composables/agent/referenceOptions'
import { namedReference, referenceKinds, type Reference } from '@/composables/agent/references'

const props = defineProps<{ reading: boolean; suggestion?: { query: string; items: ReferenceOption[]; loading: boolean } }>()
defineEmits<{ pick: [kind: Reference['type']]; select: [item: Reference]; image: [] }>()
const panel = ref<HTMLElement>()
const active = ref(0)
const firstKind = computed(() => props.suggestion || props.reading ? 0 : 1)
watch(() => props.suggestion, () => {
  active.value = 0
  panel.value?.scrollTo(0, 0)
})

function navigate(key: string) {
  if (!['ArrowDown', 'ArrowUp', 'Enter'].includes(key)) return false
  const rows = panel.value!.querySelectorAll<HTMLButtonElement>('button:enabled')
  if (!rows.length) return true
  if (key === 'Enter') rows[active.value]?.click()
  else {
    active.value = (active.value + (key === 'ArrowDown' ? 1 : -1) + rows.length) % rows.length
    rows[active.value].scrollIntoView({ block: 'nearest' })
  }
  return true
}

defineExpose({ navigate })
</script>

<template>
  <div ref="panel" class="add-menu" role="menu" aria-label="添加内容" @mousedown.prevent>
    <template v-if="suggestion?.query">
      <span v-if="suggestion.loading" role="status">正在搜索…</span>
      <span v-else-if="!suggestion.items.length" role="status">没有匹配的内容</span>
      <button v-for="(item, i) in suggestion.items" :key="i" type="button" tabindex="-1" role="menuitem"
        :class="{ active: active === i }" @mousemove="active = i" @click="$emit('select', namedReference(item.target, item.title))">
        <component :is="referenceKinds[item.target.type].icon" :class="item.target.type" :size="19" />
        <strong>{{ item.title }}</strong>
        <span>{{ item.detail }}</span>
        <small>{{ referenceKinds[item.target.type].name }}</small>
      </button>
    </template>
    <template v-else>
      <button v-if="!suggestion" type="button" tabindex="-1" role="menuitem" :disabled="reading" :class="{ active: !reading && active === 0 }"
        @mousemove="active = 0" @click="$emit('image')">
        <ImagePlus class="image-icon" :size="19" />添加图片<span>从设备中选择照片或截图</span>
      </button>
      <button v-for="(action, kind, i) in referenceKinds" :key="kind" type="button" tabindex="-1" role="menuitem"
        :class="{ active: active === i + firstKind }"
        @mousemove="active = i + firstKind" @click="$emit('pick', kind)">
        <component :is="action.icon" :class="kind" :size="19" />添加{{ action.name }}<span>{{ action.hint }}</span>
      </button>
    </template>
  </div>
</template>

<style scoped>
.add-menu {
  position: absolute;
  inset: auto 0 calc(100% + 5px);
  z-index: 2;
  max-height: min(44dvh, 380px);
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: 7px;
  border-radius: var(--radius-modal);
  background: var(--color-surface);
  border: var(--card-border);
  box-shadow: var(--shadow-dropdown);
}
button {
  display: flex;
  align-items: center;
  gap: 11px;
  width: 100%;
  padding: 0 10px;
  min-height: 42px;
  border: 0;
  background: transparent;
  border-radius: var(--radius-card);
  font-size: var(--font-size-base);
  color: var(--color-text);
  white-space: nowrap;
}
button.active:enabled { color: var(--color-brand); background: var(--color-brand-soft); }
button:disabled { opacity: .55; }
svg { flex: none; color: var(--color-text-secondary); }
.image-icon { color: var(--color-info); }
.task, .proof { color: var(--color-success); }
.post, .reply { color: var(--color-brand); }
.notification { color: var(--color-gold); }
strong, span { overflow: hidden; text-overflow: ellipsis; }
strong { font-weight: 500; flex: 0 0 auto; max-width: 62%; }
span, small { font-size: var(--font-size-sm); color: var(--color-text-muted); }
small { margin-left: auto; }
[role=status] { display: block; padding: 10px; }
</style>
