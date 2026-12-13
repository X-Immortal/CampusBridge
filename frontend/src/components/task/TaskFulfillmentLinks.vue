<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowRight } from '@lucide/vue'
import { listTaskFulfillments } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import { fulfillmentStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'

const route = useRoute()
const props = defineProps<{ taskId: number; activeId?: number }>()
const { data, loading, error, load } = useRequest<Schema<'FulfillmentView'>[]>()

function reload() {
  return load(() => listTaskFulfillments(props.taskId))
}

const records = computed(() => data.value?.filter(item => route.meta.admin || item.id !== props.activeId))
watch(() => props.taskId, reload, { immediate: true })
</script>

<template>
  <section v-if="error || records?.length || (route.meta.admin && loading)" :class="{ 'paper-surface task-subsection': route.meta.admin }">
    <details :open="!!route.meta.admin || !!error">
      <summary>{{ route.meta.admin ? '履约记录' : '过往协作' }}（{{ records?.length ?? 0 }}）</summary>
      <LoadState :loading="loading" :error="error" @retry="reload">
        <div class="fulfillment-links">
          <router-link
            v-for="item in records"
            :key="item.id"
            class="fulfillment-link"
            :class="{ 'fulfillment-link--active': item.id === activeId }"
            :to="{ name: route.meta.admin ? 'admin-fulfillment' : 'fulfillment-detail', params: { fulfillmentId: item.id } }"
          >
            <div class="actions">
              <strong v-if="route.meta.admin">履约 #{{ item.id }}</strong>
              <DisplayLabel :value="item.status" :labels="fulfillmentStatuses" />
              <span v-if="item.id === activeId" class="cb-badge cb-badge--brand">当前履约</span>
            </div>
            <div class="fulfillment-link__right tabular">
              <span class="muted">接单于 {{ formatDateTime(item.acceptedAt) }}</span>
              <ArrowRight :size="14" aria-hidden="true" />
            </div>
          </router-link>
        </div>
      </LoadState>
    </details>
  </section>
</template>

<style scoped>
.task-subsection summary { cursor: pointer; color: var(--color-text-secondary); font-size: var(--font-size-sm); }
.fulfillment-links {
  margin-top: 12px;
  display: grid;
  gap: 8px;
}

.fulfillment-link {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 14px;
  padding: 12px 14px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  transition: border-color var(--transition-fast), background-color var(--transition-fast);
}

.fulfillment-link:hover {
  border-color: var(--color-brand-border);
  background: var(--color-surface-hover);
}

.fulfillment-link--active {
  border-color: var(--color-brand-border);
  background: var(--color-brand-soft);
}

.fulfillment-link__right {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--color-brand);
}
</style>
