<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()
const links = [
  ['admin-dashboard', '运营看板'], ['admin-verifications', '实名审核'],
  ['admin-content-reviews', '内容审核'], ['admin-reports', '举报处理'], ['admin-disputes', '履约争议']
]
</script>

<template>
  <el-container direction="vertical">
    <header class="app-header">
      <div class="app-header-inner">
        <router-link class="brand" to="/admin">CampusBridge 管理端</router-link>
        <nav class="nav-links" aria-label="管理导航">
          <template v-for="[name, label] in links" :key="name">
            <router-link v-if="router.hasRoute(name)" :to="{ name }">{{ label }}</router-link>
          </template>
        </nav>
        <router-link class="account-nav" to="/">返回用户端</router-link>
      </div>
    </header>
    <el-main class="app-main"><router-view /></el-main>
  </el-container>
</template>

<style scoped>
.app-main :deep(.admin-filter) {
  width: 144px;
}
</style>
