<script setup lang="ts">
import { ref } from 'vue'
import { getNotification } from '@/api/notification'
import { formatDateTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import { X } from '@lucide/vue'
import { referenceKinds, referenceLabel, referenceRoute, type Reference } from '@/composables/references'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import LoadingIndicator from '@/components/shared/LoadingIndicator.vue'

defineProps<{ item: Reference; removable?: boolean; removeLabel?: string; wrap?: boolean }>()
defineEmits<{ remove: [] }>()
const visible = ref(false)
const { data, load, error, loading } = useRequest<Awaited<ReturnType<typeof getNotification>>>()
function previewNotification(id: number) {
  visible.value = true
  void load(() => getNotification(id))
}
</script>

<template>
  <span class="reference" :class="{ wrap }" :data-tip="removable ? referenceLabel(item) : undefined">
    <component :is="referenceKinds[item.type].icon" :size="16" :aria-label="referenceKinds[item.type].name" />
    <button v-if="item.type === 'notification'" class="name" type="button" @click="previewNotification(item.notificationId)">
      {{ referenceLabel(item) }}
    </button>
    <BrowseLink v-else class="name" :to="referenceRoute(item)">{{ referenceLabel(item) }}</BrowseLink>
    <button v-if="removable" type="button" class="remove" :aria-label="removeLabel || '移除' + referenceLabel(item)" @click="$emit('remove')"><X :size="14" /></button>
  </span>
  <el-dialog v-if="visible" v-model="visible" title="通知详情" width="min(92vw, 440px)" append-to-body align-center>
    <LoadingIndicator v-if="loading" layout="document" />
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
.reference.wrap { display: inline; vertical-align: baseline; }
.wrap > svg { vertical-align: -0.15em; margin-right: 3px; }
.wrap .name { display: inline; white-space: normal; }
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
