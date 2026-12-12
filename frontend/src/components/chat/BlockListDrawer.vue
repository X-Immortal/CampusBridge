<script setup lang="ts">
import BlockList from './BlockList.vue'
const open = defineModel<boolean>({ required: true })
const emit = defineEmits<{ changed: [] }>()
</script>
<template>
  <el-drawer v-model="open" destroy-on-close title="黑名单" size="min(94vw, 420px)">
    <BlockList @changed="emit('changed')" />
  </el-drawer>
</template>
