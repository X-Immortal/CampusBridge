<script setup lang="ts">
import { X } from '@lucide/vue'
import type { Reference } from '@/api/agent'
import { referenceLabel, referenceRoute } from '@/composables/agent/references'
import BrowseLink from '@/components/shared/BrowseLink.vue'

defineProps<{ items: Reference[]; removable?: boolean }>()
defineEmits<{ remove: [index: number] }>()
</script>

<template>
  <div class="references">
    <span v-for="(item, index) in items" :key="index">
      <BrowseLink :to="referenceRoute(item)">
        {{ referenceLabel(item) }}
        <small v-if="item.type === 'task' && item.termsVersion">第 {{ item.termsVersion }} 版</small>
        <small v-if="item.type === 'draft' && item.draftVersion">第 {{ item.draftVersion }} 版</small>
      </BrowseLink>
      <button v-if="removable" type="button" :aria-label="'移除' + referenceLabel(item)" @click="$emit('remove', index)"><X :size="14" /></button>
    </span>
  </div>
</template>

<style scoped>
.references { display: flex; flex-wrap: wrap; gap: 6px; margin-block: 6px; }
span, button { display: inline-flex; align-items: center; color: var(--color-brand); }
span { background: var(--color-brand-soft); padding: 3px 9px; font-size: var(--font-size-sm); border-radius: var(--radius-sm); }
button { padding: 3px 0 3px 6px; background: transparent; border: 0; }
a:hover { text-decoration: underline; }
small { margin-left: 4px; }
</style>
