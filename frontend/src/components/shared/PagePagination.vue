<script setup lang="ts">
import { useMediaQuery } from '@/composables/useMediaQuery'

const compact = useMediaQuery('(max-width: 480px)')
const props = defineProps<{ total?: number; size?: number }>()
const page = defineModel<number>({ required: true })
</script>

<template>
  <el-pagination
    v-if="(props.total ?? 0) > (props.size ?? 20)"
    v-model:current-page="page"
    background
    :layout="compact ? 'prev, slot, next' : 'prev, pager, next, total'"
    :page-size="props.size ?? 20"
    :total="props.total"
  >
    <span v-if="compact" class="tabular">{{ page }} / {{ Math.ceil((props.total ?? 0) / (props.size ?? 20)) }}</span>
  </el-pagination>
</template>
