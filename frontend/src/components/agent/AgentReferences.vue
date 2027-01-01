<script setup lang="ts">
import { ref } from 'vue'
import { getNotification } from '@/api/notification'
import { formatDateTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import { X } from '@lucide/vue'
import type { Reference } from '@/api/agent'
import { referenceKinds, referenceLabel, referenceRoute } from '@/composables/agent/references'
import BrowseLink from '@/components/shared/BrowseLink.vue'

defineProps<{ items: Reference[]; removable?: boolean; inline?: boolean }>()
defineEmits<{ remove: [index: number] }>()
const visible = ref(false)
const { data, load, error, loading } = useRequest<Awaited<ReturnType<typeof getNotification>>>()
function previewNotification(id: number) {
  visible.value = true
  void load(() => getNotification(id))
}
</script>

<template>
  <span class="references" :class="{ inline }">
    <span v-for="(item, index) in items" :key="index" class="reference" :title="referenceLabel(item)">
      <component :is="referenceKinds[item.type].icon" :size="16" :aria-label="referenceKinds[item.type].name" />
      <button v-if="item.type === 'notification'" class="name" type="button" @click="previewNotification(item.notificationId)">
        {{ referenceLabel(item) }}
      </button>
      <BrowseLink v-else class="name" :to="referenceRoute(item)">{{ referenceLabel(item) }}</BrowseLink>
      <button v-if="removable" type="button" class="remove" :aria-label="'移除' + referenceLabel(item)" @click="$emit('remove', index)"><X :size="14" /></button>
    </span>
  </span>
  <el-dialog v-if="visible" v-model="visible" title="通知详情" width="min(92vw, 440px)" append-to-body align-center>
    <p v-if="loading">正在读取通知…</p>
    <p v-else-if="error">{{ error }}</p>
    <template v-else-if="data">
      <strong>{{ data.title }}</strong>
      <p class="preserve-lines">{{ data.content }}</p>
      <time>{{ formatDateTime(data.createdAt) }}</time>
    </template>
  </el-dialog>
</template>

<style scoped>
.references { display: flex; flex-wrap: wrap; gap: 4px 10px; margin-bottom: 4px; }
.references.inline { display: inline-flex; vertical-align: -0.1em; max-width: 100%; margin: 0 0.12em; }
.inline .reference { gap: 3px; }
.inline .name { text-decoration: none; font-weight: 500; }
.reference { display: inline-flex; align-items: center; max-width: 100%; min-width: 0; gap: 4px; color: var(--color-brand); }
.reference > svg { flex: none; }
button { padding: 0; background: transparent; border: 0; }
.name { display: block; min-width: 0; max-width: 18em; white-space: nowrap; text-overflow: ellipsis; overflow: hidden; color: inherit; font: inherit; }
.name:hover { text-decoration: underline; }
.remove { display: grid; place-items: center; flex: none; width: 20px; height: 20px; border-radius: 50%; color: var(--color-text-muted); }
.remove:hover { background: var(--color-surface-active); }
@media (hover: hover) {
  .reference:not(:hover, :focus-within) .remove { opacity: 0; }
}
</style>
