<script setup lang="ts">
const props = defineProps<{ total?: number; size?: number }>()
const page = defineModel<number>({ required: true })
</script>

<template>
  <el-pagination
    v-if="(props.total ?? 0) > (props.size ?? 20)"
    v-model:current-page="page"
    background
    layout="prev, pager, next, total"
    :page-size="props.size ?? 20"
    :total="props.total"
  />
</template>
