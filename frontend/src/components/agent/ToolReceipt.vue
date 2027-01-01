<script setup lang="ts">
import { computed, ref } from 'vue'
import type { AgentSchema } from '@/api/agent'
import { receipt } from '@/composables/agent/receipt'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import AgentFields from './AgentFields.vue'

const props = defineProps<{ call?: AgentSchema<'ToolCallItem'>; result: AgentSchema<'ToolResultItem'> }>()
const info = computed(() => receipt(props.result, props.call))
const preview = ref(false)
</script>

<template>
  <div class="receipt" :class="{ failed: info.failed }">
    <details v-if="info.fields">
      <summary>
        <component :is="info.icon" :size="15" aria-hidden="true" />
        {{ info.title }}
      </summary>
      <AgentFields :data="info.fields" />
    </details>
    <div v-else class="summary">
      <component :is="info.icon" :size="15" aria-hidden="true" />
      <span>{{ info.title }}</span>
      <el-button v-if="info.image" link type="primary" @click="preview = true">查看原图</el-button>
    </div>
    <template v-if="info.failed">
      <span v-if="info.text">{{ info.text }}</span>
      <span v-for="(error, index) in info.errors" :key="index">{{ error }}</span>
      <span v-if="info.unknown && !info.text.includes('可能已生效')">操作可能已生效，请先核对记录。</span>
      <BrowseLink v-if="info.route" class="action-link" :to="info.route">查看业务记录</BrowseLink>
    </template>
    <BrowseLink v-if="info.record" class="action-link" :to="info.record.to">{{ info.record.label }}</BrowseLink>
    <el-dialog v-if="info.image && preview" v-model="preview" title="原图" append-to-body align-center width="min(94vw, 640px)">
      <BusinessImage :src="info.image" alt="业务原图" fit="contain" class="original" />
    </el-dialog>
  </div>
</template>

<style scoped>
.receipt { display: flex; flex-wrap: wrap; align-items: center; gap: 5px 10px; font-size: var(--font-size-sm); color: var(--color-text-muted); }
.summary { display: flex; align-items: center; gap: 6px; }
summary::before { order: 1; }
summary svg, .summary svg { flex: none; }
.action-link { min-width: 0; }
details[open] { width: 100%; }
.failed { color: var(--color-warning-text); }
.failed > span { width: 100%; }
.original { width: 100%; max-height: 70dvh; }
</style>
