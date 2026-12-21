<script setup lang="ts">
import { computed } from 'vue'
import { useMediaQuery } from '@/composables/useMediaQuery'

const props = defineProps<{ total?: number; size?: number; pagerCount?: number; variant?: 'sidebar' | 'simple' }>()
const page = defineModel<number>({ required: true })
const mobile = useMediaQuery('(max-width: 480px)')
const pageSize = computed(() => props.size ?? 20)
const layout = computed(() => {
  if (props.variant) return 'prev, pager, next'
  return mobile.value ? 'prev, slot, next' : 'prev, pager, next, total'
})
</script>

<template>
  <el-pagination
    v-if="total != null"
    v-model:current-page="page"
    hide-on-single-page
    :background="variant !== 'sidebar'"
    :size="variant === 'sidebar' ? 'small' : undefined"
    :pager-count="pagerCount ?? (variant ? 5 : 7)"
    :layout="layout"
    :page-size="pageSize"
    :total="total"
  >
    <span v-if="mobile && !variant" class="tabular">{{ page }} / {{ Math.ceil(total / pageSize) }}</span>
  </el-pagination>
</template>
