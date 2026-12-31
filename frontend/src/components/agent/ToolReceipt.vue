<script setup lang="ts">
import { computed, ref } from 'vue'
import type { AgentSchema } from '@/api/agent'
import { receipt, toolTitle } from '@/composables/agent/receipt'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import AgentFields from './AgentFields.vue'

const props = defineProps<{ call?: AgentSchema<'ToolCallItem'>; result: AgentSchema<'ToolResultItem'> }>()
const info = computed(() => receipt(props.result, props.call))
const title = computed(() => toolTitle(props.call?.name) + ' · ' +
  (info.value.unknown ? '结果不明' : info.value.failed ? '办理失败' : '已完成'))
const preview = ref(false)
</script>

<template>
  <div class="receipt" :class="{ failed: info.failed }">
    <details v-if="info.fields !== undefined">
      <summary>{{ title }}</summary>
      <AgentFields :data="info.fields" />
    </details>
    <span v-else-if="!info.plain">{{ title }}</span>
    <span v-if="info.text">{{ info.text }}</span>
    <span v-for="(error, index) in info.errors" :key="index">{{ error }}</span>
    <span v-if="info.unknown && !info.text.includes('可能已生效')">操作可能已生效，请先核对记录。</span>
    <BrowseLink v-if="info.unknown" class="action-link" :to="info.route">查看业务记录</BrowseLink>
    <BrowseLink v-if="info.record" class="action-link" :to="info.record.to">{{ info.record.label }}</BrowseLink>
    <el-button v-if="info.image" link type="primary" @click="preview = true">查看原图</el-button>
    <el-dialog v-if="info.image && preview" v-model="preview" title="原图" append-to-body align-center width="min(94vw, 640px)">
      <BusinessImage :src="info.image" alt="业务原图" fit="contain" class="original" />
    </el-dialog>
  </div>
</template>

<style scoped>
.receipt { display: grid; justify-items: start; gap: 5px; font-size: var(--font-size-sm); color: var(--color-text-muted); }
.failed, .failed summary { color: var(--color-warning-text); }
.original { width: 100%; max-height: 70dvh; }
</style>
