<script setup lang="ts">
import { ref } from 'vue'
import { getNotification } from '@/api/notification'
import { formatDateTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import { X } from '@lucide/vue'
import type { Reference } from '@/api/agent'
import { referenceLabel, referenceRoute } from '@/composables/agent/references'
import BrowseLink from '@/components/shared/BrowseLink.vue'

defineProps<{ items: Reference[]; removable?: boolean }>()
defineEmits<{ remove: [index: number] }>()
const visible = ref(false)
const { data, load, error, loading } = useRequest<Awaited<ReturnType<typeof getNotification>>>()
function previewNotification(id: number) {
  visible.value = true
  void load(() => getNotification(id))
}
</script>

<template>
  <div class="references">
    <span v-for="(item, index) in items" :key="index">
      <button v-if="item.type === 'notification'" type="button" @click="previewNotification(item.notificationId)">
        {{ referenceLabel(item) }}
      </button>
      <BrowseLink v-else :to="referenceRoute(item)">
        {{ referenceLabel(item) }}
        <small v-if="item.type === 'task' && item.termsVersion">第 {{ item.termsVersion }} 版</small>
        <small v-if="item.type === 'draft' && item.draftVersion">第 {{ item.draftVersion }} 版</small>
      </BrowseLink>
      <button v-if="removable" type="button" :aria-label="'移除' + referenceLabel(item)" @click="$emit('remove', index)"><X :size="14" /></button>
    </span>
  </div>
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
.references { display: flex; flex-wrap: wrap; gap: 6px; margin-block: 6px; }
span, button { display: inline-flex; align-items: center; color: var(--color-brand); }
span { background: var(--color-brand-soft); padding: 3px 9px; font-size: var(--font-size-sm); border-radius: var(--radius-sm); }
button { padding: 3px 0 3px 6px; background: transparent; border: 0; }
a:hover { text-decoration: underline; }
small { margin-left: 4px; }
</style>
