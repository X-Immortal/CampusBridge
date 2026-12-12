<script setup lang="ts">
import { useSessionStore } from '@/stores/session'
import zhCn from 'element-plus/es/locale/lang/zh-cn'

const session = useSessionStore()
</script>

<template>
  <el-config-provider :locale="zhCn">
    <router-view v-if="session.ready && (!$route.meta.auth || session.identity) && Boolean($route.meta.admin) === session.isAdmin" :key="session.sessionVersion" />
  </el-config-provider>
</template>
