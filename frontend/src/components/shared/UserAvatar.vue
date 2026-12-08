<script setup lang="ts">
import { computed } from 'vue'
import BusinessImage from './BusinessImage.vue'

const props = withDefaults(defineProps<{
  src?: string | null
  name?: string | null
  size?: 'xs' | 'sm' | 'md' | 'lg'
  preview?: boolean
}>(), {
  size: 'md',
  preview: false
})

const palette = [
  { bg: '#f5eaf8', fg: '#7a2887', border: '#c99ed3' },
  { bg: '#e1f6ec', fg: '#196845', border: '#7dc9a4' },
  { bg: '#e5f2fb', fg: '#1e5073', border: '#8cbbe0' },
  { bg: '#fef1dc', fg: '#91470c', border: '#e3af70' },
  { bg: '#fdebe9', fg: '#96261d', border: '#e6978f' }
] as const

const initial = computed(() => {
  const clean = props.name?.trim()
  return clean ? clean.slice(0, 1).toUpperCase() : '同'
})

const swatch = computed(() => {
  const text = props.name?.trim() || 'campus'
  let hash = 0
  for (let i = 0; i < text.length; i++) hash = (hash * 31 + text.charCodeAt(i)) >>> 0
  return palette[hash % palette.length]
})
</script>

<template>
  <span class="user-avatar" :class="`user-avatar--${size}`">
    <BusinessImage
      v-if="src"
      :src="src"
      :alt="name ? `${name} 的头像` : '头像'"
      :preview="preview"
      class="user-avatar__img"
    />
    <span
      v-else
      class="user-avatar__fallback"
      :style="{ backgroundColor: swatch.bg, color: swatch.fg, borderColor: swatch.border }"
      aria-hidden="true"
    >
      {{ initial }}
    </span>
  </span>
</template>

<style scoped>
.user-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  border-radius: 50%;
  overflow: hidden;
  vertical-align: middle;
}

:root[data-style='retro'] .user-avatar {
  border-radius: var(--radius-sm);
}

.user-avatar--xs {
  width: 24px;
  height: 24px;
  font-size: 0.72rem;
}

.user-avatar--sm {
  width: 32px;
  height: 32px;
  font-size: 0.82rem;
}

.user-avatar--md {
  width: 42px;
  height: 42px;
  font-size: 1rem;
}

.user-avatar--lg {
  width: 68px;
  height: 68px;
  font-size: 1.5rem;
}

.user-avatar__img {
  width: 100%;
  height: 100%;
  display: block;
}

.user-avatar__fallback {
  width: 100%;
  height: 100%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  border: 1px solid transparent;
  border-radius: 50%;
  user-select: none;
}

:root[data-style='retro'] .user-avatar__fallback {
  border-radius: var(--radius-sm);
}
</style>
