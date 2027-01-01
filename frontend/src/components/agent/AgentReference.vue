<script setup lang="ts">
import { computed, ref } from 'vue'
import { getNotification } from '@/api/notification'
import { formatDateTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import { X } from '@lucide/vue'
import { referenceKinds, referenceLabel, referenceRoute, type Reference } from '@/composables/agent/references'
import BrowseLink from '@/components/shared/BrowseLink.vue'

const props = defineProps<{ item: Reference; removable?: boolean }>()
defineEmits<{ remove: [] }>()
const tip = computed(() => {
  const { item, removable } = props
  if (removable) return
  const kind = referenceKinds[item.type].name
  return item.label && item.label !== kind ? kind + ' · ' + item.label : kind
})
const visible = ref(false)
const { data, load, error, loading } = useRequest<Awaited<ReturnType<typeof getNotification>>>()
function previewNotification(id: number) {
  visible.value = true
  void load(() => getNotification(id))
}
</script>

<template>
  <span class="reference" :title="removable ? referenceLabel(item) : undefined"
    :data-tip="tip" data-tip-class="agent-link-tip">
    <component :is="referenceKinds[item.type].icon" :size="16" :aria-label="referenceKinds[item.type].name" />
    <button v-if="item.type === 'notification'" class="name" type="button" @click="previewNotification(item.notificationId)">
      {{ referenceLabel(item) }}
    </button>
    <BrowseLink v-else class="name" :to="referenceRoute(item)">{{ referenceLabel(item) }}</BrowseLink>
    <button v-if="removable" type="button" class="remove" :aria-label="'移除' + referenceLabel(item)" @click="$emit('remove')"><X :size="14" /></button>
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
.reference {
  position: relative;
  display: inline-flex;
  align-items: center;
  vertical-align: -0.1em;
  max-width: calc(100% - 0.24em);
  margin: 0 0.12em;
  gap: 3px;
  color: var(--color-brand);
}
.reference > svg { flex: none; }
button { padding: 0; background: transparent; border: 0; }
.name { display: block; min-width: 0; max-width: 18em; white-space: nowrap; text-overflow: ellipsis; overflow: hidden; color: inherit; font: inherit; font-weight: 500; text-decoration: none; }
.name:is(:hover, :focus-visible) { text-decoration: underline dashed 1px; text-underline-offset: 0.18em; }
.remove { display: grid; place-items: center; flex: none; width: 20px; height: 20px; border-radius: 50%; color: var(--color-text-muted); }
.remove:hover { background: var(--color-surface-active); }
@media (hover: hover) {
  .remove { position: absolute; left: -2px; opacity: 0; background: var(--color-brand-soft); color: var(--color-brand); }
  .reference:is(:hover, :focus-within) .remove { opacity: 1; }
  .reference:has(.remove):is(:hover, :focus-within) > svg { visibility: hidden; }
}
</style>
