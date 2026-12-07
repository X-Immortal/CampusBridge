<script setup lang="ts">
import { useSessionStore } from '@/stores/session'
import zhCn from 'element-plus/es/locale/lang/zh-cn'

const session = useSessionStore()
</script>

<template>
  <el-config-provider :locale="zhCn">
    <router-view :key="session.sessionVersion" />
  </el-config-provider>
</template>
