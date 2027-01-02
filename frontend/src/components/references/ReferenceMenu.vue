<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { ImagePlus } from '@lucide/vue'
import type { ReferenceGroup } from '@/composables/referenceOptions'
import { namedReference, referenceKinds, type Reference } from '@/composables/references'
import LoadingIndicator from '@/components/shared/LoadingIndicator.vue'

const props = defineProps<{
  allowImage?: boolean
  reading?: boolean
  kinds?: readonly Reference['type'][]
  suggestion?: { query: string; items: ReferenceGroup[]; loading: boolean }
}>()
const emit = defineEmits<{ pick: [kind: Reference['type']]; select: [item: Reference]; image: [] }>()
const panel = ref<HTMLElement>()
const active = ref(0)
const kinds = props.kinds ?? Object.keys(referenceKinds) as Reference['type'][]
const query = computed(() => props.suggestion?.query ?? '')
const groups = computed(() => {
  const categories = kinds.filter(kind => ('添加' + referenceKinds[kind].name).includes(query.value))
  const groups = [{
    name: '分类',
    options: categories.map(kind => ({
      kind, title: '添加' + referenceKinds[kind].name, detail: referenceKinds[kind].hint,
      choose: () => emit('pick', kind)
    }))
  }]
  for (const { kind, items } of props.suggestion?.items ?? []) {
    groups.push({
      name: referenceKinds[kind].name,
      options: items.map(item => ({
        kind, title: item.title, detail: item.detail ?? '',
        choose: () => emit('select', namedReference(item.target, item.title))
      }))
    })
  }
  return groups.filter(group => group.options.length)
})
const image = { choose: () => emit('image') }
const showImage = computed(() => props.allowImage && !props.suggestion)
const options = computed(() => {
  const rows = groups.value.flatMap(group => group.options)
  return showImage.value && !props.reading ? [image, ...rows] : rows
})
const selected = computed(() => options.value[active.value])
const status = computed(() => {
  if (!props.suggestion || !query.value) return ''
  if (props.suggestion.loading) return ''
  const results = props.suggestion.items
  if (results.some(group => group.failed)) {
    return results.every(group => group.failed) ? '搜索失败，请稍后再试' : '部分内容搜索失败'
  }
  return groups.value.length ? '' : '没有匹配的内容'
})

watch(query, () => {
  active.value = 0
  panel.value?.scrollTo(0, 0)
})

function navigate(key: string) {
  if (!['ArrowDown', 'ArrowUp', 'Enter'].includes(key)) return false
  const count = options.value.length
  if (!count) return true
  if (key === 'Enter') selected.value?.choose()
  else {
    active.value = (active.value + (key === 'ArrowDown' ? 1 : -1) + count) % count
    void nextTick(() => panel.value?.querySelector('.active')?.scrollIntoView({ block: 'nearest' }))
  }
  return true
}

defineExpose({ navigate })
</script>

<template>
  <div ref="panel" class="add-menu" role="menu" aria-label="添加内容" @mousedown.prevent>
    <button v-if="showImage" type="button" tabindex="-1" role="menuitem" :disabled="reading" :class="{ active: selected === image }"
      @mousemove="active = 0" @click="image.choose">
      <ImagePlus class="image-icon" :size="19" />添加图片<span>从设备中选择照片或截图</span>
    </button>
    <div v-for="group in groups" :key="group.name" role="group" :aria-label="group.name">
      <div v-if="query" class="heading" aria-hidden="true">{{ group.name }}</div>
      <button v-for="(option, i) in group.options" :key="i" type="button" tabindex="-1" role="menuitem"
        :class="{ active: selected === option }" @mousemove="active = options.indexOf(option)" @click="option.choose">
        <component :is="referenceKinds[option.kind].icon" :class="option.kind" :size="19" />
        <strong>{{ option.title }}</strong>
        <span v-if="option.detail">{{ option.detail }}</span>
      </button>
    </div>
    <LoadingIndicator v-if="query && suggestion?.loading" />
    <span v-else-if="status" role="status">{{ status }}</span>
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
[role=status] { padding: 10px; }
span[role=status] { display: block; }
</style>
