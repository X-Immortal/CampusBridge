<script setup lang="ts">
import BlockList from './BlockList.vue'
const open = defineModel<boolean>({ required: true })
</script>
<template>
  <el-drawer v-model="open" destroy-on-close title="黑名单" size="min(94vw, 420px)">
    <BlockList />
  </el-drawer>
</template>
