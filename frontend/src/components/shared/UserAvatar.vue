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

const initial = computed(() => {
  const clean = props.name?.trim()
  return clean ? clean.slice(0, 1).toUpperCase() : '同'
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
    <span v-else class="user-avatar__fallback" aria-hidden="true">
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
  width: 22px;
  height: 22px;
  font-size: 0.7rem;
}

.user-avatar--sm {
  width: 30px;
  height: 30px;
  font-size: 0.8rem;
}

.user-avatar--md {
  width: 40px;
  height: 40px;
  font-size: 0.96rem;
}

.user-avatar--lg {
  width: 64px;
  height: 64px;
  font-size: 1.45rem;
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
  background: var(--color-surface-subtle);
  color: var(--color-text-secondary);
  border: 1px solid var(--color-border);
  border-radius: 50%;
  user-select: none;
}

:root[data-style='retro'] .user-avatar__fallback {
  border-radius: var(--radius-sm);
  border-color: var(--color-border-ink);
  color: var(--color-text);
}
</style>
