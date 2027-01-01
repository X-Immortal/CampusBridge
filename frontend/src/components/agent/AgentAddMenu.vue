<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ImagePlus } from '@lucide/vue'
import type { ReferenceOption } from '@/composables/agent/referenceOptions'
import { namedReference, referenceKinds, type Reference } from '@/composables/agent/references'

const props = defineProps<{ reading: boolean; suggestion?: { query: string; items: ReferenceOption[]; loading: boolean } }>()
defineEmits<{ pick: [kind: Reference['type']]; select: [item: Reference]; image: [] }>()
const panel = ref<HTMLElement>()
const active = ref(0)
const kinds = Object.keys(referenceKinds) as Reference['type'][]
const query = computed(() => props.suggestion?.query ?? '')
const categories = computed(() => kinds.filter(kind => ('添加' + referenceKinds[kind].name).includes(query.value)))
const firstKind = computed(() => props.suggestion || props.reading ? 0 : 1)
const groups = computed(() => {
  const items = props.suggestion?.items ?? []
  let offset = categories.value.length
  return kinds.flatMap(kind => {
    const matches = items.filter(item => item.target.type === kind)
    if (!matches.length) return []
    const group = { kind, items: matches, offset }
    offset += matches.length
    return [group]
  })
})

watch(query, () => {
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
    <button v-if="!suggestion" type="button" tabindex="-1" role="menuitem" :disabled="reading" :class="{ active: !reading && active === 0 }"
      @mousemove="active = 0" @click="$emit('image')">
      <ImagePlus class="image-icon" :size="19" />添加图片<span>从设备中选择照片或截图</span>
    </button>
    <div v-if="categories.length" role="group" aria-label="分类">
      <div v-if="query" class="heading" aria-hidden="true">分类</div>
      <button v-for="(kind, i) in categories" :key="kind" type="button" tabindex="-1" role="menuitem"
        :class="{ active: active === i + firstKind }" @mousemove="active = i + firstKind" @click="$emit('pick', kind)">
        <component :is="referenceKinds[kind].icon" :class="kind" :size="19" />添加{{ referenceKinds[kind].name }}<span>{{ referenceKinds[kind].hint }}</span>
      </button>
    </div>
    <template v-if="suggestion && query">
      <span v-if="suggestion.loading" role="status">正在搜索…</span>
      <span v-else-if="!categories.length && !groups.length" role="status">没有匹配的内容</span>
      <div v-for="{ kind, items, offset } in groups" :key="kind" role="group" :aria-label="referenceKinds[kind].name">
        <div class="heading" aria-hidden="true">{{ referenceKinds[kind].name }}</div>
        <button v-for="(item, i) in items" :key="i" type="button" tabindex="-1" role="menuitem"
          :class="{ active: active === offset + i }" @mousemove="active = offset + i" @click="$emit('select', namedReference(item.target, item.title))">
          <component :is="referenceKinds[kind].icon" :class="kind" :size="19" />
          <strong>{{ item.title }}</strong>
          <span v-if="item.detail">{{ item.detail }}</span>
        </button>
      </div>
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
.heading { padding: 8px 10px 3px; line-height: 20px; }
.heading + button { scroll-margin-top: 31px; }
button.active:enabled { color: var(--color-brand); background: var(--color-brand-soft); }
button:disabled { opacity: .55; }
svg { flex: none; color: var(--color-text-secondary); }
.image-icon { color: var(--color-info); }
.task, .proof { color: var(--color-success); }
.post, .reply { color: var(--color-brand); }
.notification { color: var(--color-gold); }
strong, span { overflow: hidden; text-overflow: ellipsis; }
strong { font-weight: 500; }
strong:not(:last-child) { flex: none; max-width: 68%; }
span, .heading { font-size: var(--font-size-sm); color: var(--color-text-muted); }
[role=status] { display: block; padding: 10px; }
</style>
